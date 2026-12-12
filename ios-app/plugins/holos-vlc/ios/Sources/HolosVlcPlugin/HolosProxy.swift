import Foundation
import Network

/// Proxy HTTP local (127.0.0.1) que busca o vídeo pela conexão do próprio app (URLSession) e entrega
/// ao player. Resolve o caso do provedor que redireciona filmes para servidores cujo nome o player
/// (AVPlayer/VLC) não consegue resolver (erro -1003), enquanto o URLSession do app consegue.
/// Suporta Range (avançar/voltar), HEAD e repete o pedido se o servidor de destino falhar antes de
/// responder (o provedor sorteia outro servidor a cada pedido).
final class HolosProxy {
    static let shared = HolosProxy()

    private let queue = DispatchQueue(label: "holos.proxy")
    private var listener: NWListener?
    private var port: UInt16 = 0
    private var waiting: [(UInt16?) -> Void] = []
    private var targets: [String: (URL, String)] = [:]

    /// Registra a URL e devolve o endereço local que o player deve abrir.
    func local(for url: URL, userAgent: String, done: @escaping (URL?) -> Void) {
        start { port in
            guard let port = port else { return done(nil) }
            let token = UUID().uuidString.replacingOccurrences(of: "-", with: "").lowercased()
            self.queue.async {
                self.targets[token] = (url, userAgent)
                let ext = url.pathExtension.isEmpty ? "mp4" : url.pathExtension
                done(URL(string: "http://127.0.0.1:\(port)/v/\(token).\(ext)"))
            }
        }
    }

    func target(for token: String) -> (URL, String)? {
        queue.sync { targets[token] }
    }

    private func start(_ done: @escaping (UInt16?) -> Void) {
        queue.async {
            if self.port != 0 { return done(self.port) }
            self.waiting.append(done)
            if self.listener != nil { return }
            do {
                let params = NWParameters.tcp
                params.allowLocalEndpointReuse = true
                params.requiredLocalEndpoint = NWEndpoint.hostPort(host: "127.0.0.1", port: .any)
                let l = try NWListener(using: params)
                l.newConnectionHandler = { conn in
                    ProxyConnection(conn: conn, proxy: self).begin()
                }
                l.stateUpdateHandler = { [weak self] state in
                    guard let self = self else { return }
                    switch state {
                    case .ready:
                        self.port = l.port?.rawValue ?? 0
                        self.flush(self.port == 0 ? nil : self.port)
                    case .failed, .cancelled:
                        self.listener = nil
                        self.port = 0
                        self.flush(nil)
                    default:
                        break
                    }
                }
                self.listener = l
                l.start(queue: self.queue)
            } catch {
                self.flush(nil)
            }
        }
    }

    private func flush(_ port: UInt16?) {
        let w = waiting
        waiting = []
        w.forEach { $0(port) }
    }
}

/// Uma conexão do player: lê o pedido, busca no servidor e devolve os bytes com controle de fluxo.
final class ProxyConnection: NSObject, URLSessionDataDelegate {
    private let conn: NWConnection
    private let proxy: HolosProxy
    private let queue = DispatchQueue(label: "holos.proxy.conn")
    private var buffer = Data()
    private var session: URLSession?
    private var task: URLSessionDataTask?
    private var request: URLRequest?
    private var isHead = false
    private var responded = false
    private var attempts = 0
    private var pending = 0
    private var suspended = false
    private var closed = false
    private var keepSelf: ProxyConnection?

    init(conn: NWConnection, proxy: HolosProxy) {
        self.conn = conn
        self.proxy = proxy
    }

    func begin() {
        keepSelf = self
        conn.stateUpdateHandler = { [weak self] state in
            switch state {
            case .failed, .cancelled:
                self?.shutdown()
            default:
                break
            }
        }
        conn.start(queue: queue)
        readHead()
    }

    private func readHead() {
        conn.receive(minimumIncompleteLength: 1, maximumLength: 16384) { [weak self] data, _, isComplete, error in
            guard let self = self else { return }
            if let d = data { self.buffer.append(d) }
            if let range = self.buffer.range(of: Data("\r\n\r\n".utf8)) {
                let head = String(decoding: self.buffer[..<range.lowerBound], as: UTF8.self)
                self.handle(head: head)
                self.watchClose()
            } else if isComplete || error != nil || self.buffer.count > 65536 {
                self.shutdown()
            } else {
                self.readHead()
            }
        }
    }

    /// O player fechou a conexão (avançou para outro ponto ou fechou o vídeo): cancela o download.
    private func watchClose() {
        conn.receive(minimumIncompleteLength: 1, maximumLength: 4096) { [weak self] _, _, isComplete, error in
            guard let self = self else { return }
            if isComplete || error != nil {
                self.shutdown()
            } else {
                self.watchClose()
            }
        }
    }

    private func handle(head: String) {
        let lines = head.components(separatedBy: "\r\n")
        let parts = (lines.first ?? "").split(separator: " ")
        guard parts.count >= 2 else { return reply(status: 400) }
        isHead = parts[0].uppercased() == "HEAD"
        let path = String(parts[1])
        let name = path.split(separator: "/").last.map(String.init) ?? ""
        let token = name.split(separator: ".").first.map(String.init) ?? ""
        guard let target = proxy.target(for: token) else { return reply(status: 404) }
        let (url, ua) = target

        var req = URLRequest(url: url)
        req.httpMethod = isHead ? "HEAD" : "GET"
        req.setValue(ua, forHTTPHeaderField: "User-Agent")
        req.timeoutInterval = 30
        for line in lines.dropFirst() {
            guard let colon = line.firstIndex(of: ":") else { continue }
            let key = line[..<colon].trimmingCharacters(in: .whitespaces)
            let value = line[line.index(after: colon)...].trimmingCharacters(in: .whitespaces)
            if key.lowercased() == "range" || key.lowercased() == "if-range" {
                req.setValue(value, forHTTPHeaderField: key)
            }
        }
        request = req
        startTask()
    }

    private func startTask() {
        guard let req = request, !closed else { return }
        attempts += 1
        let cfg = URLSessionConfiguration.default
        cfg.requestCachePolicy = .reloadIgnoringLocalCacheData
        cfg.urlCache = nil
        let delegateQueue = OperationQueue()
        delegateQueue.maxConcurrentOperationCount = 1
        delegateQueue.underlyingQueue = queue
        let s = URLSession(configuration: cfg, delegate: self, delegateQueue: delegateQueue)
        session = s
        let t = s.dataTask(with: req)
        task = t
        t.resume()
    }

    private func reply(status: Int) {
        let text = "HTTP/1.1 \(status) Erro\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        conn.send(content: Data(text.utf8), completion: .contentProcessed { [weak self] _ in self?.shutdown() })
    }

    func urlSession(_ session: URLSession, dataTask: URLSessionDataTask, didReceive response: URLResponse,
                    completionHandler: @escaping (URLSession.ResponseDisposition) -> Void) {
        guard !closed else { return completionHandler(.cancel) }
        responded = true
        let h = response as? HTTPURLResponse
        let status = h?.statusCode ?? 200
        let reason = status == 206 ? "Partial Content" : (status < 400 ? "OK" : "Error")
        var head = "HTTP/1.1 \(status) \(reason)\r\n"
        let fields = h?.allHeaderFields ?? [:]
        func field(_ name: String) -> String? {
            for (k, v) in fields where (k as? String)?.lowercased() == name.lowercased() { return v as? String }
            return nil
        }
        head += "Content-Type: \(field("Content-Type") ?? response.mimeType ?? "video/mp4")\r\n"
        if let len = field("Content-Length") {
            head += "Content-Length: \(len)\r\n"
        } else if response.expectedContentLength > 0 {
            head += "Content-Length: \(response.expectedContentLength)\r\n"
        }
        if let cr = field("Content-Range") { head += "Content-Range: \(cr)\r\n" }
        head += "Accept-Ranges: \(field("Accept-Ranges") ?? "bytes")\r\n"
        head += "Connection: close\r\n\r\n"
        conn.send(content: Data(head.utf8), completion: .contentProcessed { _ in })
        completionHandler(isHead ? .cancel : .allow)
        if isHead { finishStream() }
    }

    func urlSession(_ session: URLSession, dataTask: URLSessionDataTask, didReceive data: Data) {
        guard !closed else { return }
        pending += data.count
        let count = data.count
        conn.send(content: data, completion: .contentProcessed { [weak self] error in
            guard let self = self else { return }
            self.queue.async {
                self.pending -= count
                if error != nil {
                    self.shutdown()
                } else if self.suspended && self.pending < 2_000_000 {
                    self.suspended = false
                    self.task?.resume()
                }
            }
        })
        // Controle de fluxo: não acumula mais de ~8 MB na memória se o player ler devagar.
        if pending > 8_000_000 && !suspended {
            suspended = true
            dataTask.suspend()
        }
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        guard !closed else { return }
        if error != nil && !responded && attempts < 3 {
            // O servidor sorteado falhou antes de responder: pede de novo (vem outro servidor).
            self.session?.finishTasksAndInvalidate()
            startTask()
            return
        }
        if !responded {
            return reply(status: 502)
        }
        finishStream()
    }

    private func finishStream() {
        conn.send(content: nil, contentContext: .finalMessage, isComplete: true, completion: .contentProcessed { [weak self] _ in
            self?.shutdown()
        })
    }

    private func shutdown() {
        queue.async {
            guard !self.closed else { return }
            self.closed = true
            self.task?.cancel()
            self.session?.invalidateAndCancel()
            self.session = nil
            self.conn.cancel()
            self.keepSelf = nil
        }
    }
}

import Foundation
import UIKit
import Capacitor

/// Player do Holos TV com o motor do VLC. Toca MKV, AVI e qualquer formato que o AVPlayer não abre,
/// com faixas de áudio e legendas. Chamado do JS por
/// `VlcPlayer.play({ url, title, startAt, live, idleMin, userAgent })`; a promessa só resolve quando
/// o player fecha, com { position, duration, ended }. Erro antes de começar a tocar rejeita a promessa
/// (o JS então tenta o player da Apple).
@objc(HolosVlcPlugin)
public class HolosVlcPlugin: CAPPlugin, CAPBridgedPlugin {
    public let identifier = "HolosVlcPlugin"
    public let jsName = "VlcPlayer"
    public let pluginMethods: [CAPPluginMethod] = [
        CAPPluginMethod(name: "play", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "stop", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "available", returnType: CAPPluginReturnPromise),
        CAPPluginMethod(name: "proxy", returnType: CAPPluginReturnPromise)
    ]

    private weak var screen: VlcPlayerViewController?

    @objc func available(_ call: CAPPluginCall) {
        call.resolve(["ok": true])
    }

    /// Endereço local (127.0.0.1) que busca o vídeo pela conexão do app. Resolve { url }.
    @objc func proxy(_ call: CAPPluginCall) {
        guard let raw = call.getString("url"), let url = URL(string: raw) else {
            call.reject("URL inválida")
            return
        }
        let ua = call.getString("userAgent") ?? "VLC/3.0.20 LibVLC/3.0.20"
        HolosProxy.shared.local(for: url, userAgent: ua, lan: call.getBool("lan") ?? false) { local in
            if let local = local {
                call.resolve(["url": local.absoluteString])
            } else {
                call.reject("Proxy local indisponível")
            }
        }
    }

    @objc func play(_ call: CAPPluginCall) {
        guard let raw = call.getString("url"), let url = URL(string: raw) else {
            call.reject("URL inválida")
            return
        }
        let options = VlcPlayerViewController.Options(
            url: url,
            title: call.getString("title") ?? "",
            startAt: call.getDouble("startAt") ?? 0,
            live: call.getBool("live") ?? false,
            idleMin: call.getInt("idleMin") ?? 0,
            userAgent: call.getString("userAgent") ?? "VLC/3.0.20 LibVLC/3.0.20",
            airplayHandoff: call.getBool("airplayHandoff") ?? false
        )
        DispatchQueue.main.async {
            self.screen?.close(error: nil)
            let vc = VlcPlayerViewController(options: options)
            vc.onProgress = { [weak self] state in
                self?.notifyListeners("progress", data: state)
            }
            vc.onFinish = { result, error in
                if let error = error {
                    call.reject(error)
                } else {
                    call.resolve(result)
                }
            }
            self.screen = vc
            guard let host = self.bridge?.viewController else {
                call.reject("Sem tela para abrir o player")
                return
            }
            var top: UIViewController = host
            while let p = top.presentedViewController { top = p }
            top.present(vc, animated: true)
        }
    }

    @objc func stop(_ call: CAPPluginCall) {
        DispatchQueue.main.async {
            self.screen?.close(error: nil)
            call.resolve()
        }
    }
}

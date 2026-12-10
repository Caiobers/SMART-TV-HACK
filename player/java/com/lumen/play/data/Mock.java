package com.lumen.play.data;

import java.util.ArrayList;
import java.util.List;

/**
 * Dados de exemplo (fictícios) para validar o visual antes de conectar a API Xtream.
 * Nenhum título, canal ou lista real: só nomes inventados.
 */
public final class Mock {
    private Mock() {}

    private static long next = 1;

    private static Media movie(String title, String genre, String year, int min, String age, String syn, String... badges) {
        Media m = new Media(Media.MOVIE, next++, title);
        m.genre = genre;
        m.year = year;
        m.durationMin = min;
        m.age = age;
        m.synopsis = syn;
        m.badges = badges;
        return m;
    }

    private static Media series(String title, String genre, String year, String seasons, String age, String syn, String... badges) {
        Media m = new Media(Media.SERIES, next++, title);
        m.genre = genre;
        m.year = year;
        m.subtitle = seasons;
        m.age = age;
        m.synopsis = syn;
        m.badges = badges;
        return m;
    }

    public static List<Media> featured() {
        List<Media> l = new ArrayList<>();
        l.add(movie("Horizonte de Vidro", "Ficção científica", "2025", 128, "14",
                "Uma engenheira orbital descobre que a estação onde nasceu está se afastando da Terra e tem 72 horas para decidir quem volta para casa.",
                "4K", "HDR", "5.1"));
        l.add(series("Maré Alta", "Drama", "2024", "2 temporadas", "16",
                "Numa vila de pescadores do litoral sul, uma família guarda há trinta anos o segredo de um naufrágio que ninguém quer lembrar.",
                "4K", "Dolby Vision"));
        l.add(movie("Linha Vermelha", "Suspense policial", "2025", 117, "16",
                "Um perito em trânsito percebe que três acidentes na mesma avenida seguem um padrão impossível de ser coincidência.",
                "HD", "5.1"));
        l.add(movie("Cordilheira", "Documentário", "2024", 96, "L",
                "Dois anos acompanhando os últimos tropeiros que atravessam os Andes a cavalo, do degelo ao primeiro inverno.",
                "4K", "HDR"));
        l.add(series("Arquivo 47", "Mistério", "2025", "Nova temporada", "14",
                "Uma arquivista do Rio encontra fitas que registram acontecimentos de amanhã, todas narradas pela própria voz.",
                "4K", "HDR"));
        return l;
    }

    public static List<Media> continueWatching() {
        List<Media> l = new ArrayList<>();
        l.add(cw("Maré Alta", "T2 · E5  A Travessia", 0.62f, 18));
        l.add(cw("Horizonte de Vidro", "Filme", 0.63f, 47));
        l.add(cw("Linha Vermelha", "Filme", 0.21f, 92));
        l.add(cw("Cozinha de Fronteira", "T1 · E8  Sal e Fumaça", 0.4f, 26));
        l.add(cw("Arquivo 47", "T1 · E2  Fita Azul", 0.85f, 7));
        l.add(cw("Rota 116", "T3 · E1  Recomeço", 0.08f, 49));
        return l;
    }

    private static Media cw(String title, String sub, float p, int left) {
        Media m = new Media(Media.EPISODE, next++, title);
        m.subtitle = sub;
        m.progress = p;
        m.remainingMin = left;
        return m;
    }

    public static List<Media> channels() {
        List<Media> l = new ArrayList<>();
        l.add(ch(4, "N24", "Notícias 24", "Jornal da Tarde", "14:00 – 15:30", 0.55f, "Painel Econômico"));
        l.add(ch(12, "ARENA", "Arena Esportes", "Semifinal · ao vivo", "14:30 – 16:30", 0.3f, "Pós-jogo"));
        l.add(ch(21, "CINE+", "Cine Mais", "Sessão da Tarde: Cordilheira", "13:40 – 15:20", 0.72f, "Linha Vermelha"));
        l.add(ch(33, "DOCS", "Docs HD", "Oceanos Profundos", "14:15 – 15:10", 0.4f, "Cidades Invisíveis"));
        l.add(ch(40, "kids", "Kids TV", "Turma do Quintal", "14:20 – 14:45", 0.8f, "Robôs do Bairro"));
        l.add(ch(55, "MÚSICA", "Música Brasil", "Acústico ao vivo", "14:00 – 15:00", 0.65f, "Top 20"));
        l.add(ch(61, "VIAGEM", "Canal Viagem", "Rotas do Nordeste", "14:30 – 15:00", 0.2f, "Sabores do Mundo"));
        l.add(ch(72, "CULTURA", "Cultura+", "Entrevista da Semana", "14:00 – 15:00", 0.58f, "Teatro em Casa"));
        return l;
    }

    private static Media ch(int num, String logo, String name, String now, String time, float p, String nx) {
        Media m = new Media(Media.CHANNEL, next++, name);
        m.number = num;
        m.logo = logo;
        m.nowTitle = now;
        m.nowTime = time;
        m.nowProgress = p;
        m.nextTitle = nx;
        return m;
    }

    public static List<Media> recentlyAdded() {
        List<Media> l = new ArrayList<>();
        String[][] t = {
            {"Ponto Cego", "Ação", "2025"}, {"A Casa das Dunas", "Terror", "2025"}, {"Sete Luas", "Fantasia", "2024"},
            {"Cais", "Drama", "2025"}, {"Último Sinal", "Ficção científica", "2025"}, {"Vento Norte", "Aventura", "2024"},
            {"Correnteza", "Suspense", "2025"}, {"Doce Desordem", "Comédia", "2025"}, {"Atlas", "Documentário", "2024"},
            {"Fio da Navalha", "Policial", "2025"},
        };
        for (String[] s : t) l.add(movie(s[0], s[1], s[2], 100 + (int) (next * 7 % 40), "14", null));
        return l;
    }

    public static List<Media> trendingSeries() {
        List<Media> l = new ArrayList<>();
        String[][] t = {
            {"Rota 116", "Drama", "3 temporadas"}, {"Cozinha de Fronteira", "Reality", "1 temporada"},
            {"Os Herdeiros", "Drama", "2 temporadas"}, {"Zona Franca", "Suspense", "1 temporada"},
            {"Pequenos Gigantes", "Animação", "4 temporadas"}, {"Expresso Sul", "Comédia", "2 temporadas"},
            {"Sinal Verde", "Romance", "1 temporada"}, {"Terra Baixa", "Faroeste", "1 temporada"},
        };
        for (String[] s : t) l.add(series(s[0], s[1], "2025", s[2], "14", null));
        return l;
    }
}

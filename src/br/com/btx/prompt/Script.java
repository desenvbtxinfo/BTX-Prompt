package br.com.btx.prompt;

/** Um roteiro salvo. */
final class Script {
    private static final int PREVIEW_LINES = 4, WORDS_PER_MINUTE = 130;

    String id, title, text;
    long updatedAt;

    Script(String id, String title, String text, long updatedAt) {
        this.id = id; this.title = title; this.text = text;
        this.updatedAt = updatedAt;
    }

    private static String oneLine(String s) { return s.replaceAll("\\s+", " ").trim(); }

    private static String shorten(String s, int max) {
        if (s.length() <= max) return s;
        int cut = s.lastIndexOf(' ', max);
        if (cut < max / 2) cut = max;
        if (Character.isHighSurrogate(s.charAt(cut - 1))) cut--;
        return s.substring(0, cut).trim() + "…";
    }

    /** Título digitado ou, se vazio, o começo do texto. */
    static String titleFor(String typed, String text) {
        if (!oneLine(typed).isEmpty()) return oneLine(typed);
        String start = oneLine(text);
        return start.isEmpty() ? "Sem título" : shorten(start, 40);
    }

    /** As 4 primeiras linhas com conteúdo (linhas em branco são puladas). */
    String preview() {
        StringBuilder out = new StringBuilder();
        int lines = 0;
        for (String line : text.split("\n")) {
            if (oneLine(line).isEmpty()) continue;
            if (lines == PREVIEW_LINES) return out.append("…").toString();
            if (lines++ > 0) out.append('\n');
            out.append(line.trim());
        }
        return lines == 0 ? "Script vazio" : out.toString();
    }

    static int wordCount(String text) {
        String t = oneLine(text);
        return t.isEmpty() ? 0 : t.split(" ").length;
    }

    String stats() {
        int words = wordCount(text);
        int seconds = Math.round(words * 60f / WORDS_PER_MINUTE);
        String time = seconds < 60 ? seconds + " s"
                : (seconds / 60) + " min" + (seconds % 60 == 0 ? "" : " " + (seconds % 60) + " s");
        return words + (words == 1 ? " palavra" : " palavras") + " · leitura aprox. " + time;
    }
}

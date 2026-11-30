package br.com.btx.prompt;

/** Níveis de qualidade de gravação (mono). bitrate 0 = WAV sem compressão. */
final class Quality {
    final String name, tag;
    final int sampleRate, bitrate;

    private Quality(String name, String tag, int sampleRate, int bitrate) {
        this.name = name; this.tag = tag; this.sampleRate = sampleRate; this.bitrate = bitrate;
    }

    static final Quality[] ALL = {
        new Quality("Básica", "basica", 22050, 48000),
        new Quality("Média", "media", 44100, 96000),
        new Quality("Alta", "alta", 48000, 192000),
        new Quality("Estúdio", "estudio", 48000, 0),
    };

    boolean isWav() { return bitrate == 0; }

    String extension() { return isWav() ? ".wav" : ".m4a"; }

    String description() {
        String hz = sampleRate == 22050 ? "22,05 kHz" : sampleRate == 44100 ? "44,1 kHz" : "48 kHz";
        String format = isWav() ? "WAV 16 bits, sem compressão" : "AAC " + (bitrate / 1000) + " kbps";
        int bytesPerSecond = isWav() ? sampleRate * 2 : bitrate / 8;
        long tenthsMb = Math.round(bytesPerSecond * 60 / 100000.0);
        return format + " · " + hz + " · aprox. " + (tenthsMb / 10) + "," + (tenthsMb % 10) + " MB/min";
    }
}

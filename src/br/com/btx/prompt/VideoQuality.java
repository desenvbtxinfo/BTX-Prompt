package br.com.btx.prompt;

/** Níveis de qualidade da gravação de vídeo (H.264 + AAC em MP4, 16:9). */
final class VideoQuality {
    final String name, tag;
    final int width, height, bitrate;

    private VideoQuality(String name, String tag, int width, int height, int bitrate) {
        this.name = name; this.tag = tag; this.width = width; this.height = height; this.bitrate = bitrate;
    }

    static final VideoQuality[] ALL = {
        new VideoQuality("HD 720p", "720p", 1280, 720, 6000000),
        new VideoQuality("Full HD 1080p", "1080p", 1920, 1080, 14000000),
    };

    static final int AUDIO_RATE = 48000, AUDIO_BITRATE = 128000;

    String description() {
        long bytesPerSecond = (bitrate + AUDIO_BITRATE) / 8L;
        long tenthsMb = Math.round(bytesPerSecond * 60 / 100000.0);
        return "MP4 H.264 · " + (bitrate / 1000000) + " Mbps · áudio AAC 128 kbps · aprox. "
                + (tenthsMb / 10) + "," + (tenthsMb % 10) + " MB/min";
    }
}

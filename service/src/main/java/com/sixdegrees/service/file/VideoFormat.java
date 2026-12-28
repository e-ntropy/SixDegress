package com.sixdegrees.service.file;

import java.util.Locale;

final class VideoFormat {
    private VideoFormat() {}

    static String contentType(String key) {
        if (key == null || key.lastIndexOf('.') < 0) return null;
        switch (key.substring(key.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)) {
            case "mp4":
            case "m4v": return "video/mp4";
            case "webm": return "video/webm";
            case "ogg":
            case "ogv": return "video/ogg";
            case "mov": return "video/quicktime";
            default: return null;
        }
    }
}

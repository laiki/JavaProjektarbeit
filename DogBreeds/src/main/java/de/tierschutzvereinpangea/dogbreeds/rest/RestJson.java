package de.tierschutzvereinpangea.dogbreeds.rest;

import java.util.List;

/** Small JSON writer for the fixed REST response shapes. */
final class RestJson {
    private RestJson() { }

    static String array(String key, List<String> values) {
        StringBuilder json = new StringBuilder("{\"ok\":true,\"")
                .append(key).append("\":[");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) json.append(',');
            json.append(quote(values.get(i)));
        }
        return json.append("]}").toString();
    }

    static String path(String value) {
        return "{\"ok\":true,\"path\":" + quote(value) + "}";
    }

    static String breed(String name, int imageCount, int thumbnailCount) {
        return "{\"ok\":true,\"name\":" + quote(name)
                + ",\"images\":" + imageCount
                + ",\"thumbnails\":" + thumbnailCount + "}";
    }

    static String error(String message) {
        return "{\"ok\":false,\"error\":" + quote(message) + "}";
    }

    static String quote(String value) {
        StringBuilder json = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char character = value.charAt(i);
            switch (character) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                default -> {
                    if (character < 0x20) {
                        json.append(String.format("\\u%04x", (int) character));
                    } else {
                        json.append(character);
                    }
                }
            }
        }
        return json.append('"').toString();
    }
}

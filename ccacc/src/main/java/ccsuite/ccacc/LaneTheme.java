package ccsuite.ccacc;

import module java.base;

/** A Claude Code colour theme in one lane's colour: the fclaude theme (a green one) with every colour turned to the lane's hue, keeping each colour's own saturation and lightness. */
final class LaneTheme {

    static String of(String template, String launcher, String color) {
        var hue = hsl(color)[0];
        var out = Pattern.compile("#[0-9a-fA-F]{6}").matcher(template).replaceAll(m -> {
            var c = hsl(m.group());
            return Matcher.quoteReplacement(hex(hue, c[1], c[2]));
        });
        return out.replaceFirst("\"name\"\\s*:\\s*\"[^\"]*\"", "\"name\": \"" + launcher + "\"");
    }

    static double[] hsl(String hex) {
        var r = Integer.parseInt(hex.substring(1, 3), 16) / 255.0; var g = Integer.parseInt(hex.substring(3, 5), 16) / 255.0; var b = Integer.parseInt(hex.substring(5, 7), 16) / 255.0;
        var max = Math.max(r, Math.max(g, b)); var min = Math.min(r, Math.min(g, b)); var l = (max + min) / 2; var d = max - min;
        if (d == 0) return new double[]{0, 0, l};
        var s = d / (1 - Math.abs(2 * l - 1));
        var h = max == r ? ((g - b) / d) % 6 : max == g ? (b - r) / d + 2 : (r - g) / d + 4;
        return new double[]{(h * 60 + 360) % 360, s, l};
    }

    static String hex(double h, double s, double l) {
        var c = (1 - Math.abs(2 * l - 1)) * s; var x = c * (1 - Math.abs((h / 60) % 2 - 1)); var m = l - c / 2;
        var i = (int) (h / 60) % 6;
        var rgb = switch (i) { case 0 -> new double[]{c, x, 0}; case 1 -> new double[]{x, c, 0}; case 2 -> new double[]{0, c, x}; case 3 -> new double[]{0, x, c}; case 4 -> new double[]{x, 0, c}; default -> new double[]{c, 0, x}; };
        return "#%02x%02x%02x".formatted(Math.round((rgb[0] + m) * 255), Math.round((rgb[1] + m) * 255), Math.round((rgb[2] + m) * 255));
    }

    private LaneTheme() {}
}

package ccsuite.ccacc;

import module java.base;

/** Makes sure the folder of the launcher scripts is on the user's PATH, so {@code fclaude}, {@code pclaude}, {@code yclaude} ... run from any terminal. Never needs administrator rights. */
final class LanePath {

    static boolean contains(String path, Path dir, boolean windows) {
        return path != null && Arrays.stream(path.split(File.pathSeparator)).filter(d -> !d.isBlank())
                .anyMatch(d -> windows ? d.replaceAll("[\\\\/]+$", "").equalsIgnoreCase(dir.toString().replaceAll("[\\\\/]+$", "")) : Path.of(d).equals(dir));
    }

    /** One line saying what was done. On Windows the user's own PATH (registry, new terminals) gets the folder; elsewhere a line in ~/.profile. */
    static String ensure(Path dir, String path, boolean windows, Path home) {
        if (contains(path, dir, windows)) return dir + " is on the PATH";
        try {
            return windows ? windowsUser(dir) : profile(dir, home);
        } catch (Exception e) {
            return "could not add " + dir + " to the PATH (" + e.getMessage() + "): add it yourself";
        }
    }

    static String windowsUser(Path dir) throws Exception {
        var script = "$p=[Environment]::GetEnvironmentVariable('Path','User'); $d='" + dir.toString().replace("'", "''") + "'; "
                + "if(($p -split ';') -notcontains $d){[Environment]::SetEnvironmentVariable('Path',($p.TrimEnd(';')+';'+$d),'User'); 'added'} else {'present'}";
        var pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", script).redirectErrorStream(true);
        var p = pb.start();
        var out = new String(p.getInputStream().readAllBytes()).strip();
        if (p.waitFor() != 0) throw new IOException(out);
        return out.equals("added") ? "added " + dir + " to your PATH: open a new terminal to use the launchers" : dir + " is already on your PATH: open a new terminal";
    }

    static String profile(Path dir, Path home) throws IOException {
        var file = home.resolve(".profile");
        var line = "export PATH=\"" + dir + ":$PATH\"   # ccacc launchers";
        var text = Files.exists(file) ? Files.readString(file) : "";
        if (text.contains(dir.toString())) return dir + " is already in " + file;
        Files.writeString(file, text + (text.isEmpty() || text.endsWith("\n") ? "" : "\n") + line + "\n");
        return "added " + dir + " to " + file + ": open a new terminal to use the launchers";
    }

    private LanePath() {}
}

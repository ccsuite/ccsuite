package ccsuite.ccacc;

import module java.base;

/**
 * The small scripts that make {@code yclaude}, {@code p2claude} ... commands: one per paid lane that has a folder of its own, each just {@code ccacc lane <launcher> %*}. They go in
 * the folder that holds ccacc when it is on the PATH (so they are on the PATH too), else in ~/ccsuite/ccacc/bin. A file of that name that is not one of ours is never overwritten.
 */
final class LaneScripts {

    static final String MARK = "ccacc lane launcher";

    /** The two fixed lanes, each with the ccacc command it runs: the paid lane and the free lane. Written even before any organisation lane exists. */
    static final Map<String, String> FIXED = Map.of("pclaude", "ccacc pclaude", "fclaude", "ccacc fclaude");

    static Path defaultDir(String path, boolean windows) {
        var names = windows ? List.of("ccacc.exe", "ccacc.cmd", "ccacc.bat") : List.of("ccacc");
        return Arrays.stream(path == null ? new String[0] : path.split(File.pathSeparator)).filter(d -> !d.isBlank()).map(Path::of)
                .filter(d -> names.stream().anyMatch(n -> Files.isRegularFile(d.resolve(n)))).findFirst().orElse(Path.of(System.getProperty("user.home"), "ccsuite", "ccacc", "bin"));
    }

    /** Writes the scripts; one line each for what was written or why not. */
    static List<String> write(List<OrgLane> lanes, Path dir, boolean windows) throws IOException {
        Files.createDirectories(dir);
        var out = new ArrayList<String>();
        var wanted = new TreeMap<String, String>(FIXED);
        for (var l : lanes) if (!l.free() && l.configDir() != null) wanted.put(l.launcher(), "ccacc lane " + l.launcher());
        wanted.forEach((name, command) -> {
            try { out.add(one(dir, name, command, windows)); } catch (IOException e) { out.add(name + ": " + e.getMessage()); }
        });
        return out;
    }

    /** One script; a file of that name that is not ours is never touched. */
    static String one(Path dir, String name, String command, boolean windows) throws IOException {
        var file = dir.resolve(name + (windows ? ".bat" : ""));
        if (Files.exists(file) && !Files.readString(file).contains(MARK)) return file + " exists and is not a lane launcher: left alone";
        var text = windows ? "@echo off\r\nREM " + MARK + " (written by ccacc, rewritten when the lane changes)\r\n" + command + " %*\r\n"
                : "#!/bin/sh\n# " + MARK + " (written by ccacc, rewritten when the lane changes)\nexec " + command + " \"$@\"\n";
        if (!Files.exists(file) || !Files.readString(file).equals(text)) Files.writeString(file, text);
        if (!windows) file.toFile().setExecutable(true);
        return "wrote " + file;
    }

    /** Deletes the script of a launcher name that no lane uses any more, but only when it is one of ours. Null when there was nothing to remove. */
    static String retire(Path dir, String launcher, boolean windows) throws IOException {
        var file = dir.resolve(launcher + (windows ? ".bat" : ""));
        if (!Files.isRegularFile(file) || !Files.readString(file).contains(MARK)) return null;
        Files.delete(file);
        return "removed " + file;
    }

    private LaneScripts() {}
}

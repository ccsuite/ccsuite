package ccsuite.ccacc;

/** The notice shown once, before the lanes (and so the free lane) are first switched on. Accepting it is remembered in the lane settings. */
final class FreeNotice {
    static final String TEXT = "The free lane uses your own free claude.ai accounts the way a browser does. "
        + "This is not an official interface and may stop working, or may not be allowed by your account's terms; you are responsible for reading and following them. "
        + "It is meant for trying Claude Code and for a short pause while a paid limit resets, not for daily work: for that, buy a plan.";

    private FreeNotice() {}

    /** True when the lanes may not be switched on yet because the notice has not been accepted. */
    static boolean needed(LaneSettings l) { return !l.freeNoticeAccepted(); }

    static void accept(LaneSettings l) { l.freeNoticeAccepted(true); }

    /** The refusal text of the command line: the notice and how to accept it. */
    static String refusal() { return TEXT + "\nTo accept this and switch the lanes on, run: ccacc lanes on --yes"; }
}

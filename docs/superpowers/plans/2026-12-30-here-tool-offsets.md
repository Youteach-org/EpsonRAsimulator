# Native defaults, Here and tool-relative offsets

Align XY constructors to measured native R/A/NF/J4F0/J6F0 defaults. Retain
existing examples' intended Flip posture by declaring it explicitly, not by
weakening configuration checks. Here observes current TCP and posture at its
execution boundary; point assignment must not capture compile-time pose.
Read-only current-pose operations reserve the same simulation coordinator to
avoid races with motion. Tool offsets follow measured Epson transform/order.

Verify with source regression, native reference observations, full suite/APK,
and an isolated RC+ USB Android task using Here and tool-local offsets. Original
programs untouched, all work simulation-only. Unsupported winding remains an
explicit rejection; no silent posture substitution.

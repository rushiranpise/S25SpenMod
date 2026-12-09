# Xposed entry point is named in assets/xposed_init.
-keep class io.github.rushiranpise.spenmod.SpenModHook { *; }

# Hook, action and bridge code is reached from the entry point. Keep names stable so
# LSPosed logs and stack traces stay readable.
-keep class io.github.rushiranpise.spenmod.xposed.** { *; }

-dontwarn de.robv.android.xposed.**

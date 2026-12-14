package com.anland.termux;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Entry point bundled in the Termux package, never loaded from the installed APK. */
public final class AnlandBridge {
    private static final String APPLICATION_ID = "com.anland.termux";

    @SuppressWarnings("deprecation") // Inspect the installed shared UID declaration.
    public static void main(String[] args) {
        if (args.length != 1 || args[0].isEmpty()) {
            System.err.println("usage: AnlandBridge SOCKET_PATH");
            System.exit(1);
        }

        try {
            Context context = CompatibleBridge.createContext();
            if (context == null)
                throw new IOException("could not create an Android system context");

            PackageInfo app = findApp(context.getPackageManager());
            if (app == null) {
                System.err.println("anland: Anland Termux APK was not found or is not visible; bridge skipped");
            } else if (app.sharedUserId == null) {
                CompatibleBridge.start(context, args[0]);
            }
        } catch (Exception e) {
            System.err.println("anland: could not start the compatible bridge: " + e);
            System.exit(1);
        }
    }

    private static PackageInfo findApp(PackageManager packages)
            throws IOException, InterruptedException {
        try {
            return packages.getPackageInfo(APPLICATION_ID, 0);
        } catch (PackageManager.NameNotFoundException ignored) {
            // Some Android builds filter the PackageManager result for app_process.
            // Use the same APK lookup as the old command, but only read its manifest.
        }

        Process query = new ProcessBuilder("/system/bin/pm", "path", APPLICATION_ID)
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(
                query.getInputStream(), StandardCharsets.UTF_8))) {
            String base = null;
            for (String line; (line = lines.readLine()) != null;) {
                if (base == null && line.startsWith("package:"))
                    base = line.substring("package:".length());
            }
            if (query.waitFor() != 0 || base == null)
                return null;
            PackageInfo info = packages.getPackageArchiveInfo(base, 0);
            if (info == null || !APPLICATION_ID.equals(info.packageName))
                throw new IOException("could not read the Anland Termux APK manifest");
            return info;
        } finally {
            query.destroy();
        }
    }
}

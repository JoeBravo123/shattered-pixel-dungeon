package com.badlogic.gdx.backends.iosrobovm;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.backends.iosrobovm.bindings.metalangle.MGLContext;
import com.badlogic.gdx.backends.iosrobovm.bindings.metalangle.MGLLayer;
import com.badlogic.gdx.graphics.GL20;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

// Keep this adapter in the backend package for the package-private makeCurrent hook.
public final class CheckedMetalApplication extends IOSApplication {
    public CheckedMetalApplication(ApplicationListener listener, IOSApplicationConfiguration config) {
        super(listener, config);
    }

    @Override
    protected IOSGraphics createGraphics() {
        logStartup("MetalANGLE startup", false);
        return new CheckedGraphics(this);
    }

    private static final class CheckedGraphics extends IOSGraphics {
        CheckedGraphics(CheckedMetalApplication app) {
            super(app, app.config, app.input, app.config.useGL30);
        }

        @Override
        void makeCurrent() {
            // IOSGraphics calls this from its constructor before reading GL_VERSION.
            // Keep the normal per-frame path unchanged, including after resume.
            if (glVersion != null) {
                super.makeCurrent();
                return;
            }
            if (context == null || context.getHandle() == 0) {
                throw failure("MetalANGLE context was not created");
            }
            if (probe("initial", MGLContext.setCurrentContext(context))) return;

            // Clear any stale binding left on the launch thread, then try the view surface.
            MGLContext.setCurrentContext(null);
            MGLLayer layer = view.getGlLayer();
            if (layer != null && probe("layer", MGLContext.setCurrentContextForLayer(context, layer))) return;

            MGLContext.setCurrentContext(null);
            if (probe("rebind", MGLContext.setCurrentContext(context))) return;
            throw failure("MetalANGLE GL_VERSION unavailable after rebind");
        }

        private boolean probe(String stage, boolean bound) {
            MGLContext active = MGLContext.currentContext();
            boolean matches = active != null && active.getHandle() == context.getHandle();
            String version = bound && matches ? gl20.glGetString(GL20.GL_VERSION) : null;
            logStartup(stage + " bound=" + bound + " current=" + matches + " GL_VERSION=" + version, true);
            return version != null && !version.isEmpty();
        }

        private static IllegalStateException failure(String reason) {
            logStartup(reason, true);
            return new IllegalStateException(reason + " (see Documents/shpd-metal.log)");
        }
    }

    private static void logStartup(String line, boolean append) {
        System.err.println("[SHPD] " + line);
        try (FileWriter out = new FileWriter(new File(IOSFiles.externalPath, "shpd-metal.log"), append)) {
            out.write(line + "\n");
        } catch (IOException | SecurityException ignored) {
            // A missing sandbox log must not block startup.
        }
    }
}

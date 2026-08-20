package net.innoventa.central.service;

import org.jmouse.ai.provider.ProviderException;
import org.jmouse.ai.provider.ProviderSettings;
import org.jmouse.ai.provider.ProviderSettingsSource;

import java.util.function.Supplier;

/**
 * Which settings the call being served right now runs on.
 *
 * <p><strong>This exists because of one word the library deliberately does not have:
 * <em>application</em>.</strong> A {@code ChatRequest} carries messages and tools and nothing about
 * who is asking, which is exactly what lets the same mechanism be a library rather than a gateway's
 * internals. Central is the gateway, so the question is Central's, and this is where the answer is
 * held for the length of one call.
 *
 * <p>⚠️ <strong>Why not simply build a {@code ChatModel} per request.</strong> Every model owns a
 * {@code java.net.http.HttpClient}, which owns a selector thread and an executor. One per request
 * leaks both until garbage collection notices, under exactly the load where noticing matters. So the
 * models are built once, share this holder, and each call sets the settings around it.
 *
 * <p>⚠️ A thread-local, and it is cleared in a {@code finally}. A gateway is a request-per-thread
 * servlet application on a pooled thread: a value left behind is the next application's key.
 */
public final class CurrentProviderSettings implements ProviderSettingsSource {

    private final ThreadLocal<ProviderSettings> inForce = new ThreadLocal<>();

    /** Runs the work with these settings in force, and takes them away again whatever happens. */
    public <T> T using(ProviderSettings settings, Supplier<T> work) {
        inForce.set(settings);

        try {
            return work.get();
        } finally {
            inForce.remove();
        }
    }

    @Override
    public ProviderSettings settings() {
        ProviderSettings settings = inForce.get();

        if (settings != null) {
            return settings;
        }

        // A model reached outside `using` is a wiring mistake, and the alternative — falling back to
        // some default configuration — would answer somebody's question on somebody else's key.
        throw new ProviderException(
                "A provider was called with no settings in force for this request. Every call has to go "
                + "through CurrentProviderSettings.using(...), which is what carries the asking "
                + "application's configuration into a mechanism that has no idea applications exist.");
    }
}

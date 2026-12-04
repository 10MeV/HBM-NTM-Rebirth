package com.hbm.ntm.util;

import com.hbm.ntm.util.HbmChatBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;

/** Legacy fluent type backed by the shared chat builder. */
@Deprecated(forRemoval = false)
public class ChatBuilder {
    private final HbmChatBuilder delegate;

    private ChatBuilder(String text) {
        delegate = HbmChatBuilder.start(text);
    }

    public static ChatBuilder start(String text) { return new ChatBuilder(text); }

    public static ChatBuilder startTranslation(String text, Object... args) {
        return new ChatBuilder("").nextTranslation(text, args);
    }

    public ChatBuilder next(String text) { delegate.next(text); return this; }

    public ChatBuilder nextTranslation(String text, Object... args) {
        delegate.nextTranslation(text, args);
        return this;
    }

    public ChatBuilder color(ChatFormatting format) { delegate.color(format); return this; }

    public ChatBuilder colorAll(ChatFormatting format) { delegate.colorAll(format); return this; }

    public MutableComponent flush() { return delegate.flush(); }
}

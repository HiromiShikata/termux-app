package com.termux.app.terminal;

import androidx.annotation.Nullable;

import com.termux.app.ownercall.OwnerCallBodyDisplayText;

public final class CallToUserMessageText {

    private static final String TAG_OPEN = "<call-to-user>";
    private static final String BULLET_PREFIX = "⏺ ";

    public static final String UNREADABLE_BODY_NOTICE =
        "呼び出しの文章を読み取れませんでした。セッションを開いて内容を確認してください。";

    private CallToUserMessageText() {
    }

    /**
     * Returns the assistant message written above the last call-to-user tag line: the text from the last
     * bullet line before that tag line, up to the tag line (exclusive), with the leading bullet prefix removed
     * and trailing whitespace trimmed. Returns null when there is no tag, no bullet line before it, or the
     * resulting text is empty. The text then goes through the same display transform the in-app owner call window
     * applies to an owner call body.
     */
    @Nullable
    public static String fromTranscript(@Nullable String transcript) {
        if (transcript == null) return null;
        String[] lines = transcript.split("\n", -1);
        int tagLine = lastIndexContaining(lines, TAG_OPEN);
        if (tagLine < 0) return null;
        int bulletLine = lastBulletLineBefore(lines, tagLine);
        if (bulletLine < 0) return null;

        StringBuilder message = new StringBuilder();
        for (int index = bulletLine; index < tagLine; index++) {
            if (index == bulletLine) {
                message.append(lines[index].substring(BULLET_PREFIX.length()));
            } else {
                message.append('\n').append(lines[index]);
            }
        }
        String text = message.toString().replaceAll("\\s+$", "");
        if (text.isEmpty()) return null;
        String displayText = OwnerCallBodyDisplayText.of(text).getText();
        return displayText.isEmpty() ? null : displayText;
    }

    private static int lastIndexContaining(String[] lines, String fragment) {
        for (int index = lines.length - 1; index >= 0; index--) {
            if (lines[index].contains(fragment)) return index;
        }
        return -1;
    }

    private static int lastBulletLineBefore(String[] lines, int lineIndex) {
        for (int index = lineIndex - 1; index >= 0; index--) {
            if (lines[index].startsWith(BULLET_PREFIX)) return index;
        }
        return -1;
    }
}

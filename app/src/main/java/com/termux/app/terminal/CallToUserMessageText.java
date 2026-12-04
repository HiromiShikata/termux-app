package com.termux.app.terminal;

import androidx.annotation.Nullable;

import com.termux.app.ownercall.OwnerCallBodyDisplayText;

import java.util.Arrays;
import java.util.regex.Pattern;

public final class CallToUserMessageText {

    private static final String TAG_OPEN = "<call-to-user>";
    private static final String BULLET_PREFIX = "⏺ ";
    private static final Pattern TOOL_CALL_BULLET = Pattern.compile("^⏺ [A-Za-z_][A-Za-z0-9_]*\\(");

    public static final String UNREADABLE_BODY_NOTICE =
        "呼び出しの文章を読み取れませんでした。セッションを開いて内容を確認してください。";

    private CallToUserMessageText() {
    }

    /**
     * Returns the assistant message written above the last call-to-user tag line: the text from the last
     * bullet line after the previous tag line, up to the tag line (exclusive), with the leading bullet prefix
     * removed and trailing whitespace trimmed. A bullet on the tag line itself contributes the text before the tag. Returns null when there is no tag, no bullet line before it, or the
     * resulting text is empty. The text then goes through the same display transform the in-app owner call window
     * applies to an owner call body.
     */
    @Nullable
    public static String fromTranscript(@Nullable String transcript) {
        if (transcript == null) return null;
        String[] lines = transcript.split("\n", -1);
        int tagLine = lastIndexContaining(lines, TAG_OPEN);
        if (tagLine < 0) return null;
        int previousTagLine = tagLine == 0 ? -1 : lastIndexContaining(Arrays.copyOfRange(lines, 0, tagLine), TAG_OPEN);
        int bulletLine = lastBulletLineInRange(lines, previousTagLine + 1, tagLine);
        if (bulletLine < 0 || TOOL_CALL_BULLET.matcher(lines[bulletLine]).find()) return null;

        StringBuilder message = new StringBuilder();
        if (bulletLine == tagLine) {
            message.append(lines[tagLine].substring(BULLET_PREFIX.length(), lines[tagLine].indexOf(TAG_OPEN)));
        } else {
            message.append(lines[bulletLine].substring(BULLET_PREFIX.length()));
            for (int index = bulletLine + 1; index < tagLine; index++) {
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

    private static int lastBulletLineInRange(String[] lines, int fromLine, int toLine) {
        for (int index = toLine; index >= fromLine; index--) {
            if (lines[index].startsWith(BULLET_PREFIX)) return index;
        }
        return -1;
    }
}

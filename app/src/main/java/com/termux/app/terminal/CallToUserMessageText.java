package com.termux.app.terminal;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.termux.app.ownercall.OwnerCallBodyDisplayText;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

public final class CallToUserMessageText {

    private static final String TAG_OPEN = "<call-to-user>";
    private static final String TAG_CLOSE = "</call-to-user>";
    private static final List<String> MESSAGE_BULLET_PREFIXES = Arrays.asList("⏺ ", "● ");
    private static final String UNREADABLE_NOTICE = "呼び出しの文章を読み取れませんでした。セッションを開いて確認してください。";
    private static final Pattern TOOL_CALL_BULLET = Pattern.compile("^[⏺●] (?=[A-Za-z_]*[a-z])[A-Za-z_][A-Za-z0-9_]*\\(.*\\)\\s*$");

    private CallToUserMessageText() {
    }

    public static final class AlertBody {
        @NonNull
        public final String text;
        @Nullable
        public final String errorLogMessage;

        AlertBody(@NonNull String text, @Nullable String errorLogMessage) {
            this.text = text;
            this.errorLogMessage = errorLogMessage;
        }
    }

    @NonNull
    public static AlertBody alertBodyFor(@NonNull String sessionName, @Nullable String messageBody) {
        if (messageBody != null) return new AlertBody(messageBody, null);
        return new AlertBody(UNREADABLE_NOTICE, unreadableLogMessage(sessionName));
    }

    @NonNull
    private static String unreadableLogMessage(@NonNull String sessionName) {
        return "The call alert of session \"" + sessionName + "\" could not read the call message from the transcript: "
            + "no assistant text bullet was found above the tag, the nearest bullet is a tool call, or the text is blank";
    }

    @Nullable
    public static String fromTranscript(@Nullable String transcript) {
        if (transcript == null) return null;
        String[] lines = transcript.split("\n", -1);
        int tagLine = messageTagLine(lines);
        if (tagLine < 0) return null;
        int tagStartLine = lastIndexContaining(Arrays.copyOfRange(lines, 0, tagLine + 1), TAG_OPEN);
        if (tagStartLine < 0) return null;
        int tagOpenIndex = lines[tagStartLine].lastIndexOf(TAG_OPEN);
        int previousTagLine = tagLine == 0 ? -1 : lastIndexContaining(Arrays.copyOfRange(lines, 0, tagLine), TAG_CLOSE);
        int bulletLine = lastBulletLineInRange(lines, previousTagLine + 1, tagStartLine);
        if (bulletLine < 0 || TOOL_CALL_BULLET.matcher(lines[bulletLine]).find()) return null;

        StringBuilder message = new StringBuilder();
        int bulletPrefixLength = matchingBulletPrefixLength(lines[bulletLine]);
        if (bulletLine == tagStartLine) {
            message.append(lines[tagStartLine].substring(bulletPrefixLength, tagOpenIndex));
        } else {
            message.append(lines[bulletLine].substring(bulletPrefixLength));
            for (int index = bulletLine + 1; index < tagStartLine; index++) {
                message.append('\n').append(lines[index]);
            }
            String textBeforeTag = lines[tagStartLine].substring(0, tagOpenIndex);
            if (!textBeforeTag.isEmpty()) {
                message.append('\n').append(textBeforeTag);
            }
        }
        String text = message.toString().replaceAll("\\s+$", "");
        if (text.isEmpty()) return null;
        String displayText = OwnerCallBodyDisplayText.of(text).getText();
        return displayText.isEmpty() ? null : displayText;
    }

    private static int messageTagLine(String[] lines) {
        for (int tagLine = lines.length - 1; tagLine >= 0; tagLine--) {
            if (!lines[tagLine].contains(TAG_CLOSE)) continue;
            int previousTagLine = tagLine == 0 ? -1 : lastIndexContaining(Arrays.copyOfRange(lines, 0, tagLine), TAG_CLOSE);
            if (!isFooterTag(lines, previousTagLine + 1, tagLine)) return tagLine;
        }
        return -1;
    }

    private static boolean isFooterTag(String[] lines, int fromLine, int toLine) {
        int lastPromptLine = -1;
        for (int lineIndex = fromLine; lineIndex < toLine; lineIndex++) {
            String line = lines[lineIndex].replaceFirst("^[\\s│]+", "");
            if (line.startsWith("❯")) lastPromptLine = lineIndex;
        }
        if (lastPromptLine < 0) return false;
        for (int lineIndex = lastPromptLine + 1; lineIndex < toLine; lineIndex++) {
            if (matchingBulletPrefixLength(lines[lineIndex]) >= 0) return false;
        }
        return true;
    }

    private static int lastIndexContaining(String[] lines, String fragment) {
        for (int index = lines.length - 1; index >= 0; index--) {
            if (lines[index].contains(fragment)) return index;
        }
        return -1;
    }

    private static int lastBulletLineInRange(String[] lines, int fromLine, int toLine) {
        for (int index = toLine; index >= fromLine; index--) {
            if (matchingBulletPrefixLength(lines[index]) >= 0) return index;
        }
        return -1;
    }

    private static int matchingBulletPrefixLength(String line) {
        for (String prefix : MESSAGE_BULLET_PREFIXES) {
            if (line.startsWith(prefix)) return prefix.length();
        }
        return -1;
    }
}

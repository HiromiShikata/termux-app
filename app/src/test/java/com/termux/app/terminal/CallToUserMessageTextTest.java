package com.termux.app.terminal;

import org.junit.Assert;
import org.junit.Test;

import com.termux.app.ownercall.OwnerCallBodyDisplayText;

import java.util.Arrays;
import java.util.List;

public class CallToUserMessageTextTest {

    private static final String TAG = "<call-to-user>🔴</call-to-user>";
    private static final String BULLET = "⏺ ";
    private static final String LINUX_BULLET = "● ";

    private static final class Case {
        final String name;
        final String transcript;
        final String expected;

        Case(String name, String transcript, String expected) {
            this.name = name;
            this.transcript = transcript;
            this.expected = expected;
        }
    }

    private static String lines(String... lines) {
        return String.join("\n", Arrays.asList(lines));
    }

    private static final List<Case> CASES = Arrays.asList(
        new Case("one message",
            lines(BULLET + "Please approve the plan.", TAG),
            "Please approve the plan."),
        new Case("a call tag whose open and close are on different lines keeps the message above it",
            lines(BULLET + "Please review the diff", "<call-to-user>", "  please review the diff  ", "</call-to-user>"),
            "Please review the diff"),
        new Case("an all-capital parenthesised bullet is prose, not a tool call",
            lines(BULLET + "OK(see below)", TAG),
            "OK(see below)"),
        new Case("an open tag without its close does not replace the complete call",
            lines(BULLET + "First message", TAG, "output", BULLET + "Later text", "<call-to-user>"),
            "First message"),
        new Case("multi-line message keeps blank lines and order",
            lines(BULLET + "Line one", "", "  indented line", "", "Line three", TAG),
            lines("Line one", "", "  indented line", "", "Line three")),
        new Case("only the last message before the last tag counts",
            lines(BULLET + "Older text", TAG, "output", BULLET + "Newer text", "body", TAG),
            lines("Newer text", "body")),
        new Case("tag interior may be any non-empty text",
            lines(BULLET + "Ask", "<call-to-user>needs input</call-to-user>"),
            "Ask"),
        new Case("no bullet before the tag",
            lines("plain output", TAG),
            null),
        new Case("empty message body after trimming",
            lines(BULLET, "", "   ", TAG),
            null),
        new Case("no tag in the transcript",
            lines(BULLET + "Some message", "more output"),
            null),
        new Case("two tags in one bullet block yield no message",
            lines(BULLET + "Plan A", TAG, "Plan B", TAG),
            null),
        new Case("a bullet on the tag line keeps the text before the tag",
            lines(BULLET + "Older", "output", BULLET + "Please approve " + TAG),
            "Please approve"),
        new Case("text before the tag on a continuation line is kept",
            lines(BULLET + "Line one", "Line two. " + TAG),
            "Line one\nLine two."),
        new Case("a prose bullet that starts with a parenthesised word is kept",
            lines(BULLET + "API(v2)の件で確認をお願いします。", TAG),
            "API(v2)の件で確認をお願いします。"),
        new Case("a bullet on the tag line never falls back to an older message",
            lines(BULLET + "Bash(git status)", "  On branch main", BULLET + "Approve " + TAG),
            "Approve"),
        new Case("a tool call bullet with output containing a tag yields no message",
            lines(BULLET + "Bash(cat CallToUserMessageTextTest.java)", "private static final String TAG = \"" + TAG + "\";", "more output", TAG),
            null),
        new Case("bullet line that is the tag line's own message",
            BULLET + TAG,
            null),
        new Case("a Linux message keeps continuation lines, a markdown table, and an indented tag",
            lines(LINUX_BULLET + "Please approve the plan.", "  The release is ready.",
                "| Item | Status |", "| --- | --- |", "| Release | Ready |", "  " + TAG),
            lines("Please approve the plan.", "  The release is ready.",
                "| Item | Status |", "| --- | --- |", "| Release | Ready |")),
        new Case("a macOS message keeps continuation lines, a markdown table, and an indented tag",
            lines(BULLET + "Please approve the plan.", "  The release is ready.",
                "| Item | Status |", "| --- | --- |", "| Release | Ready |", "  " + TAG),
            lines("Please approve the plan.", "  The release is ready.",
                "| Item | Status |", "| --- | --- |", "| Release | Ready |")),
        new Case("a Linux tool call nearest the tag is not a message",
            lines(LINUX_BULLET + "A real message", LINUX_BULLET + "Bash(ls -la)", "  ⎿  output", TAG),
            null),
        new Case("a macOS tool call nearest the tag is not a message",
            lines(BULLET + "A real message", BULLET + "Bash(ls -la)", "  ⎿  output", TAG),
            null),
        new Case("a Linux tool call before a Linux message does not affect the nearest message",
            lines(LINUX_BULLET + "Bash(ls -la)", "  ⎿  output", LINUX_BULLET + "Please approve", "  the release", TAG),
            lines("Please approve", "  the release")),
        new Case("a footer tag does not replace the message tag",
            lines(LINUX_BULLET + "Please approve the plan.", "The release is ready.", TAG,
                "", "✻ Waiting…", "────────────────", "❯ ", "────────────────",
                "  [claude] call:08:11:52 out:08:11:50 reply:--", TAG),
            lines("Please approve the plan.", "The release is ready.")),
        new Case("an inline message tag before the footer keeps the text before the tag",
            lines(LINUX_BULLET + "Please approve the plan. " + TAG, "", "✻ Waiting…",
                "────────────────", "❯ ", "────────────────",
                "  [claude] call:08:11:52 out:08:11:50 reply:--", TAG),
            "Please approve the plan."),
        new Case("a tall message without its bullet is not recovered from visible rows",
            lines("│ col │ col │", "plain text row", "another wrapped row", TAG, "", "✻ Waiting…",
                "────────────────", "❯ ", "────────────────",
                "  [claude] call:08:11:52 out:08:11:50 reply:--", TAG),
            null),
        new Case("a tall message never falls back to an older complete message",
            lines(LINUX_BULLET + "Older message", TAG, "│ col │ col │", "plain text row", TAG,
                "", "✻ Waiting…", "────────────────", "❯ ", "────────────────",
                "  [claude] call:08:11:52 out:08:11:50 reply:--", TAG),
            null),
        new Case("a footer tag after a tool call is not a message",
            lines(LINUX_BULLET + "Bash(ls)", "  ⎿  output", TAG, "", "✻ Waiting…",
                "────────────────", "❯ ", "────────────────",
                "  [claude] call:08:11:52 out:08:11:50 reply:--", TAG),
            null),
        new Case("a history prompt before a message does not become an input box",
            lines("❯ please check the release", LINUX_BULLET + "The release is ready.",
                "Please approve it.", TAG),
            lines("The release is ready.", "Please approve it.")),
        new Case("a history prompt before a message does not pair with the footer tag",
            lines("❯ please check the release", LINUX_BULLET + "The release is ready.",
                "Please approve it.", TAG, "", "✻ Waiting…", "────────────────", "❯ ",
                "────────────────", "  [claude] call:08:11:52 out:08:11:50 reply:--", TAG),
            lines("The release is ready.", "Please approve it.")),
        new Case("a history prompt does not hide the newer message",
            lines(LINUX_BULLET + "Older message", TAG, "❯ next question",
                LINUX_BULLET + "Newer answer", TAG, "", "✻ Waiting…", "────────────────", "❯ ",
                "────────────────", "  [claude] call:08:11:52 out:08:11:50 reply:--", TAG),
            "Newer answer")
    );

    @Test
    public void fromTranscriptReturnsTheLastMessageBeforeTheLastTagOrNull() {
        for (Case testCase : CASES) {
            Assert.assertEquals(testCase.name, testCase.expected,
                CallToUserMessageText.fromTranscript(testCase.transcript));
        }
    }

    @Test
    public void fromTranscriptAppliesTheSameDisplayTransformAsTheOwnerCallWindow() {
        String rawBody = "Please check <copy>the id</copy>\n> quoted line";
        String transcript = lines("⏺ " + rawBody, "<call-to-user>🔴</call-to-user>");

        Assert.assertEquals(OwnerCallBodyDisplayText.of(rawBody).getText(),
            CallToUserMessageText.fromTranscript(transcript));
    }

    @Test
    public void alertBodyForKeepsTheMessageAndLogsNothingWhenThereIsOne() {
        CallToUserMessageText.AlertBody body = CallToUserMessageText.alertBodyFor("worker", "Please approve");
        Assert.assertEquals("Please approve", body.text);
        Assert.assertNull(body.errorLogMessage);
    }

    @Test
    public void alertBodyForShowsTheExplicitErrorNoticeAndLogsTheSessionWhenThereIsNoMessage() {
        CallToUserMessageText.AlertBody body = CallToUserMessageText.alertBodyFor("worker-35907", null);
        Assert.assertEquals("呼び出しの文章を読み取れませんでした。セッションを開いて確認してください。", body.text);
        Assert.assertNotEquals(TAG, body.text);
        Assert.assertNotNull(body.errorLogMessage);
        Assert.assertTrue(body.errorLogMessage.contains("\"worker-35907\""));
        Assert.assertTrue(body.errorLogMessage.contains("could not read the call message"));
    }

    @Test
    public void fromTranscriptReturnsNullForNullTranscript() {
        Assert.assertNull(CallToUserMessageText.fromTranscript(null));
    }
}

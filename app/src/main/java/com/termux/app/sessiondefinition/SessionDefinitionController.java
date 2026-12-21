package com.termux.app.sessiondefinition;

import android.view.View;
import android.widget.ProgressBar;

import androidx.annotation.NonNull;

import com.termux.R;
import com.termux.app.TermuxActivity;
import com.termux.app.TermuxService;
import com.termux.app.consoleurl.InsecureConsoleUrlException;
import com.termux.app.terminal.DisplayedSessionOrderBeforeRebuild;
import com.termux.shared.logger.Logger;
import com.termux.shared.termux.shell.command.runner.terminal.TermuxSession;
import com.termux.terminal.TerminalSession;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SessionDefinitionController {

    private static final String LOG_TAG = "SessionDefinitionController";

    private final TermuxActivity activity;
    private final SessionDefinitionRepository repository;
    private final SessionDefinitionPlanner planner;
    private final SessionDefinitionDisappearedSessionPlanner disappearedSessionPlanner =
        new SessionDefinitionDisappearedSessionPlanner();
    private final GithubDisappearedSessionPlanner githubDisappearedSessionPlanner =
        new GithubDisappearedSessionPlanner();
    private final SessionDefinitionDuplicateSessionPlanner duplicateSessionPlanner =
        new SessionDefinitionDuplicateSessionPlanner();
    private final SessionDefinitionCapCountPlanner capCountPlanner =
        new SessionDefinitionCapCountPlanner();
    private final SessionDefinitionAlwaysPresentPriorityPlanner alwaysPresentPriorityPlanner =
        new SessionDefinitionAlwaysPresentPriorityPlanner();

    public SessionDefinitionController(TermuxActivity activity) {
        this(activity, new SessionDefinitionRepository(new TermuxSessionDefinitionUrlStore(activity),
            new SessionDefinitionAccessTokenSwitchDiagnosticsRecorder(
                com.termux.app.diagnostics.DiagnosticEventLogHolder.getInstance(), System::currentTimeMillis)),
            new SessionDefinitionPlanner());
    }

    public SessionDefinitionController(TermuxActivity activity, SessionDefinitionRepository repository, SessionDefinitionPlanner planner) {
        this.activity = activity;
        this.repository = repository;
        this.planner = planner;
    }

    public void loadAndBuildSessions() {
        loadAndBuildSessions(false);
    }

    public void loadAndBuildSessions(boolean forceRefresh) {
        String baseUrl = activity.getPreferences().getSessionDefinitionUrl().trim();
        if (baseUrl.isEmpty()) {
            activity.showToast(activity.getString(R.string.msg_session_definition_url_not_set), true);
            return;
        }

        setLoadingProgressVisible(true);

        repository.loadForRebuild(baseUrl, forceRefresh, result -> {
            try {
                notifyPartialLoad(result);
                buildSessions(result);
            } finally {
                setLoadingProgressVisible(false);
            }
            activity.setGroupingRefreshFailing(result.hasFailedGroups());
        }, exception -> {
            Logger.logStackTraceWithMessage(LOG_TAG, SessionDefinitionLogMessages.loadFailed(baseUrl), exception);
            try {
                activity.showToast(failureToastMessage(activity, exception), true);
            } finally {
                setLoadingProgressVisible(false);
            }
            activity.setGroupingRefreshFailing(true);
        });
    }

    public void refreshGroupingOnly() {
        String baseUrl = activity.getPreferences().getSessionDefinitionUrl().trim();
        if (!SessionGroupingRefreshGate.shouldRefreshGrouping(baseUrl)) {
            return;
        }
        if (!repository.isLoaded()) {
            return;
        }

        repository.loadForRebuild(baseUrl, true, result -> {
            List<SessionDefinitionEntry> displayedEntries = result.hasFailedGroups()
                ? mergeFailedGroupEntries(result.getEntries(), result) : result.getEntries();
            activity.refreshSessionGroupingEntries(displayedEntries);
            boolean wasFailing = activity.isGroupingRefreshFailing();
            activity.setGroupingRefreshFailing(result.hasFailedGroups());
            if (result.hasFailedGroups() && !wasFailing) {
                notifyPartialLoad(result);
            }
        }, exception -> {
            Logger.logStackTraceWithMessage(LOG_TAG, SessionDefinitionLogMessages.loadFailed(baseUrl), exception);
            boolean wasFailing = activity.isGroupingRefreshFailing();
            activity.setGroupingRefreshFailing(true);
            if (!wasFailing) {
                activity.showToast(failureToastMessage(activity, exception), true);
            }
        });
    }

    private void notifyPartialLoad(SessionDefinitionLoadResult result) {
        if (!result.hasFailedGroups()) {
            return;
        }
        activity.showToast(activity.getString(R.string.msg_session_definition_load_partial,
            result.getFailedGroupCount(), result.getTotalGroupCount()), true);
    }

    private static String failureToastMessage(TermuxActivity activity, Exception exception) {
        return exception instanceof InsecureConsoleUrlException
            ? exception.getMessage() : activity.getString(R.string.msg_session_definition_load_failed);
    }

    private void setLoadingProgressVisible(boolean visible) {
        ProgressBar progressBar = activity.getSessionDefinitionLoadingProgressBar();
        if (progressBar != null) {
            progressBar.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    private void buildSessions(SessionDefinitionLoadResult result) {
        List<SessionDefinitionEntry> entries = result.getEntries();
        boolean authoritativeLoad = !result.hasFailedGroups();
        String commandTemplate = activity.getPreferences().getAutosshCommand();
        List<SessionDefinitionPlannedSession> definitionSessions = planner.plan(entries, commandTemplate);
        List<SessionDefinitionPlannedSession> plannedSessions =
            alwaysPresentPriorityPlanner.planPrioritizedSessions(
                definitionSessions, alwaysPresentSessionNames(), commandTemplate);

        if (definitionSessions.isEmpty() && authoritativeLoad) {
            activity.showToast(activity.getString(R.string.msg_session_definition_no_entries), true);
        }

        reconcileDuplicateLiveSessions();

        Set<String> liveSessionNames = collectLiveSessionNames();

        List<SessionDefinitionPlannedSession> sessionsToCreate =
            SessionDefinitionExistingSessionFilter.selectSessionsToCreate(
                plannedSessions, liveSessionNames, hiddenSessionNames(),
                userRemovedSessionTimes(), System.currentTimeMillis());

        TerminalSession displayedSessionBeforeReload = activity.getCurrentSession();
        DisplayedSessionOrderBeforeRebuild displayedSessionOrderBeforeReload =
            activity.getTermuxTerminalSessionClient().captureDisplayedSessionOrderBeforeRebuild();

        if (authoritativeLoad) {
            removeSessionsWithDisappearedDefinition(entries);
        }

        int configuredLimit = activity.getPreferences().getSessionDefinitionMaxSessions();
        SessionDefinitionLimitPlan limitPlan =
            SessionDefinitionLimitPlan.forCapacity(sessionsToCreate.size(), countedLiveSessionCount(), configuredLimit);

        int createdCount = 0;
        for (SessionDefinitionPlannedSession plannedSession : sessionsToCreate) {
            if (createdCount >= limitPlan.getSessionsToCreateCount()) {
                break;
            }
            if (plannedSession.hasCommand()) {
                activity.getTermuxTerminalSessionClient().addNewAutosshSession(plannedSession.getName(), plannedSession.getCommand(), false);
            } else {
                activity.getTermuxTerminalSessionClient().addNewSession(false, plannedSession.getName(), false);
            }
            createdCount++;
        }

        if (limitPlan.exceedsLimit()) {
            activity.showToast(activity.getString(R.string.msg_session_limit_exceeded,
                configuredLimit, limitPlan.getDroppedSessionCount()), true);
        }

        activity.getTermuxTerminalSessionClient()
            .ensureCurrentSessionValidAfterRebuild(displayedSessionOrderBeforeReload);

        activity.getTermuxTerminalSessionClient()
            .restoreDisplayedSessionAfterReloadIfStillLive(displayedSessionBeforeReload);

        if (authoritativeLoad) {
            activity.refreshDisplayedSessionDefinitionEntries(entries);
        }
    }

    private List<SessionDefinitionEntry> mergeFailedGroupEntries(
        List<SessionDefinitionEntry> entries, SessionDefinitionLoadResult result) {
        Set<String> failedGroupLabels = new HashSet<>(result.getFailedGroupLabels());
        List<SessionDefinitionEntry> displayedEntries = new ArrayList<>();
        List<SessionDefinitionEntry> previousDisplayed = activity.getTermuxSessionListViewController() == null
            ? Collections.emptyList() : activity.getTermuxSessionListViewController().getEntries();
        for (SessionDefinitionEntry entry : entries) {
            if (!failedGroupLabels.contains(entry.getGroupLabel())) {
                displayedEntries.add(entry);
            }
        }

        for (SessionDefinitionEntry entry : previousDisplayed) {
            if (failedGroupLabels.contains(entry.getGroupLabel())) {
                displayedEntries.add(entry);
            }
        }
        return displayedEntries;
    }

    private Set<String> collectLiveSessionNames() {
        Set<String> liveSessionNames = new HashSet<>();
        TermuxService service = activity.getTermuxService();
        if (service == null) {
            return liveSessionNames;
        }
        for (TermuxSession termuxSession : new ArrayList<>(service.getTermuxSessions())) {
            TerminalSession terminalSession = termuxSession.getTerminalSession();
            if (terminalSession == null) {
                continue;
            }
            liveSessionNames.add(terminalSession.mSessionName);
        }
        return liveSessionNames;
    }

    private int countedLiveSessionCount() {
        TermuxService service = activity.getTermuxService();
        if (service == null) {
            return 0;
        }
        List<SessionDefinitionCapCountPlanner.CountedSession> countedSessions = new ArrayList<>();
        for (TermuxSession termuxSession : new ArrayList<>(service.getTermuxSessions())) {
            TerminalSession terminalSession = termuxSession.getTerminalSession();
            countedSessions.add(new SessionDefinitionCapCountPlanner.CountedSession(
                terminalSession == null ? null : terminalSession.mSessionName,
                terminalSession != null && terminalSession.isRunning()));
        }
        return capCountPlanner.countSessionsTowardCap(countedSessions, hiddenSessionNames());
    }

    private Set<String> hiddenSessionNames() {
        return activity.getPreferences() == null
            ? Collections.emptySet() : activity.getPreferences().getDisabledSessionNames();
    }

    private Map<String, Long> userRemovedSessionTimes() {
        return activity.getPreferences() == null
            ? Collections.emptyMap() : activity.getPreferences().getUserRemovedSessionTimes();
    }

    private void reconcileDuplicateLiveSessions() {
        TermuxService service = activity.getTermuxService();
        if (service == null) {
            return;
        }
        List<TerminalSession> terminalSessionsByIndex = new ArrayList<>();
        List<SessionDefinitionDuplicateSessionPlanner.LiveSession> liveSessions = new ArrayList<>();
        for (TermuxSession termuxSession : new ArrayList<>(service.getTermuxSessions())) {
            TerminalSession terminalSession = termuxSession.getTerminalSession();
            terminalSessionsByIndex.add(terminalSession);
            liveSessions.add(new SessionDefinitionDuplicateSessionPlanner.LiveSession(
                terminalSession == null ? null : terminalSession.mSessionName,
                terminalSession != null && terminalSession.isRunning()));
        }
        List<Integer> duplicateIndexesToRemove =
            duplicateSessionPlanner.planDuplicateSessionIndexesToRemove(liveSessions);
        for (int index : duplicateIndexesToRemove) {
            TerminalSession terminalSession = terminalSessionsByIndex.get(index);
            if (terminalSession != null) {
                activity.getTermuxTerminalSessionClient().removeSessionForRebuild(terminalSession);
            }
        }
    }

    private void removeSessionsWithDisappearedDefinition(List<SessionDefinitionEntry> currentEntries) {
        TermuxService service = activity.getTermuxService();
        if (service == null) {
            return;
        }
        Map<String, TerminalSession> sessionByName = new HashMap<>();
        List<SessionDefinitionDisappearedSessionPlanner.LiveSession> liveSessions = new ArrayList<>();
        for (TermuxSession termuxSession : new ArrayList<>(service.getTermuxSessions())) {
            TerminalSession terminalSession = termuxSession.getTerminalSession();
            if (terminalSession == null) {
                continue;
            }
            String sessionName = terminalSession.mSessionName;
            sessionByName.put(sessionName, terminalSession);
            liveSessions.add(new SessionDefinitionDisappearedSessionPlanner.LiveSession(
                sessionName, terminalSession.isRunning()));
        }
        Set<String> protectedSessionNames = new HashSet<>(alwaysPresentSessionNames());
        List<String> sessionNamesToRemove = new ArrayList<>(disappearedSessionPlanner.planSessionNamesToRemove(
            currentEntries, protectedSessionNames, liveSessions));
        sessionNamesToRemove.addAll(githubDisappearedSessionPlanner.planGithubSessionNamesToRemove(
            currentEntries, protectedSessionNames, new ArrayList<>(sessionByName.keySet()),
            shouldRemoveGithubSessionsNotInList()));
        for (String sessionName : sessionNamesToRemove) {
            TerminalSession terminalSession = sessionByName.get(sessionName);
            if (terminalSession != null) {
                activity.getTermuxTerminalSessionClient().removeSessionForRebuild(terminalSession);
            }
        }
    }

    private boolean shouldRemoveGithubSessionsNotInList() {
        return activity.getPreferences() != null
            && activity.getPreferences().shouldRemoveGithubSessionsNotInList();
    }

    private Set<String> alwaysPresentSessionNames() {
        if (activity.getPreferences() == null) {
            return Collections.emptySet();
        }
        return activity.getPreferences().getAlwaysNaSessionNames();
    }
}

package nl.petereijgermans.incident.a2a;

import io.a2a.server.agentexecution.AgentExecutor;
import io.a2a.server.agentexecution.RequestContext;
import io.a2a.server.events.EventQueue;
import io.a2a.server.tasks.TaskUpdater;
import io.a2a.spec.JSONRPCError;
import io.a2a.spec.Task;
import io.a2a.spec.TaskNotCancelableError;
import io.quarkus.arc.Arc;
import io.quarkus.arc.ManagedContext;

/// Base [AgentExecutor] that removes the task lifecycle boilerplate every incident
/// agent would otherwise repeat.
///
/// Subclasses only implement [#respond(String)] with the actual skill logic; task
/// submission, work signalling, artifact publication, failure handling and
/// cancellation are handled here.
public abstract class SkillAgentExecutor implements AgentExecutor {

    @Override
    public final void execute(RequestContext context, EventQueue eventQueue) throws JSONRPCError {
        TaskUpdater updater = new TaskUpdater(context, eventQueue);
        if (context.getTask() == null) {
            updater.submit();
        }
        updater.startWork();

        try {
            String response = respondInRequestContext(A2aMessages.textOf(context.getMessage()));
            updater.addArtifact(A2aMessages.textParts(response));
            updater.complete();
        } catch (RuntimeException e) {
            updater.fail(updater.newAgentMessage(
                    A2aMessages.textParts(agentName() + " failed: " + e.getMessage()), null));
        }
    }

    /// The A2A SDK dispatches executions on its own thread pool, where no request
    /// context is active. LangChain4j AI services are request scoped, so activate a
    /// context for the duration of the skill unless the caller already provided one.
    private String respondInRequestContext(String input) {
        ManagedContext requestContext = Arc.container().requestContext();
        if (requestContext.isActive()) {
            return respond(input);
        }
        requestContext.activate();
        try {
            return respond(input);
        } finally {
            requestContext.terminate();
        }
    }

    @Override
    public final void cancel(RequestContext context, EventQueue eventQueue) throws JSONRPCError {
        Task task = context.getTask();
        if (task == null || task.getStatus().state().isFinal()) {
            throw new TaskNotCancelableError();
        }
        new TaskUpdater(context, eventQueue).cancel();
    }

    /// Runs the skill for the given inbound text payload.
    protected abstract String respond(String input);

    /// Human readable agent name, used in failure messages.
    protected String agentName() {
        return getClass().getSimpleName();
    }
}

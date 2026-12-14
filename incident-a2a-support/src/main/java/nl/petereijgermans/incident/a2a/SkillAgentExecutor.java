package nl.petereijgermans.incident.a2a;

import io.quarkus.arc.Arc;
import io.quarkus.arc.ManagedContext;
import org.a2aproject.sdk.server.agentexecution.AgentExecutor;
import org.a2aproject.sdk.server.agentexecution.RequestContext;
import org.a2aproject.sdk.server.tasks.AgentEmitter;
import org.a2aproject.sdk.spec.A2AError;
import org.a2aproject.sdk.spec.Task;
import org.a2aproject.sdk.spec.TaskNotCancelableError;

/// Base [AgentExecutor] that removes the task lifecycle boilerplate every incident
/// agent would otherwise repeat.
///
/// Subclasses only implement [#respond(String)] with the actual skill logic; task
/// submission, work signalling, artifact publication, failure handling and
/// cancellation are handled here.
public abstract class SkillAgentExecutor implements AgentExecutor {

    @Override
    public final void execute(RequestContext context, AgentEmitter emitter) throws A2AError {
        if (context.getTask() == null) {
            emitter.submit();
        }
        emitter.startWork();

        try {
            String response = respondInRequestContext(A2aMessages.textOf(context.getMessage()));
            emitter.addArtifact(A2aMessages.textParts(response));
            emitter.complete();
        } catch (RuntimeException e) {
            emitter.fail(emitter.newAgentMessage(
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
    public final void cancel(RequestContext context, AgentEmitter emitter) throws A2AError {
        Task task = context.getTask();
        if (task == null || task.status().state().isFinal()) {
            throw new TaskNotCancelableError();
        }
        emitter.cancel();
    }

    /// Runs the skill for the given inbound text payload.
    protected abstract String respond(String input);

    /// Human readable agent name, used in failure messages.
    protected String agentName() {
        return getClass().getSimpleName();
    }
}

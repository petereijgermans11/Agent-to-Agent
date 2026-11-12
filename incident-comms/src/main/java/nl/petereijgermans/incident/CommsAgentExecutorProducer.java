package nl.petereijgermans.incident;

import io.a2a.server.agentexecution.AgentExecutor;
import io.a2a.server.agentexecution.RequestContext;
import io.a2a.server.events.EventQueue;
import io.a2a.server.tasks.TaskUpdater;
import io.a2a.spec.JSONRPCError;
import io.a2a.spec.Message;
import io.a2a.spec.Part;
import io.a2a.spec.Task;
import io.a2a.spec.TaskNotCancelableError;
import io.a2a.spec.TaskState;
import io.a2a.spec.TextPart;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import java.util.List;

@ApplicationScoped
public final class CommsAgentExecutorProducer {

    private static final String STATUS_PAGE_MARKER = "[STATUS_PAGE]";
    private static final String DECISION_MARKER = "[DECISION]";

    private final CommsAgent commsAgent;

    public CommsAgentExecutorProducer(CommsAgent commsAgent) {
        this.commsAgent = commsAgent;
    }

    @Produces
    public AgentExecutor agentExecutor() {
        return new CommsAgentExecutor(commsAgent);
    }

    private static final class CommsAgentExecutor implements AgentExecutor {

        private final CommsAgent agent;

        private CommsAgentExecutor(final CommsAgent agent) {
            this.agent = agent;
        }

        @Override
        public void execute(final RequestContext context, final EventQueue eventQueue) throws JSONRPCError {
            final TaskUpdater updater = new TaskUpdater(context, eventQueue);
            if (context.getTask() == null) {
                updater.submit();
            }
            updater.startWork();

            final String input = extractTextFromMessage(context.getMessage());
            final String response;
            if (input.contains(STATUS_PAGE_MARKER)) {
                final String payload = input.substring(input.indexOf(STATUS_PAGE_MARKER) + STATUS_PAGE_MARKER.length());
                final int decisionIndex = payload.indexOf(DECISION_MARKER);
                final String rootCause;
                final String decision;
                if (decisionIndex < 0) {
                    rootCause = payload.trim();
                    decision = "not recorded";
                } else {
                    rootCause = payload.substring(0, decisionIndex).trim();
                    decision = payload.substring(decisionIndex + DECISION_MARKER.length()).trim();
                }
                response = agent.writeStatusPage(rootCause, decision);
            } else {
                response = agent.pushBack(input);
            }

            updater.addArtifact(List.of(new TextPart(response, null)), null, null, null);
            updater.complete();
        }

        private String extractTextFromMessage(final Message message) {
            final StringBuilder textBuilder = new StringBuilder();
            if (message.getParts() != null) {
                for (final Part<?> part : message.getParts()) {
                    if (part instanceof TextPart textPart) {
                        textBuilder.append(textPart.getText());
                    }
                }
            }
            return textBuilder.toString();
        }

        @Override
        public void cancel(final RequestContext context, final EventQueue eventQueue) throws JSONRPCError {
            final Task task = context.getTask();
            if (task.getStatus().state() == TaskState.CANCELED || task.getStatus().state() == TaskState.COMPLETED) {
                throw new TaskNotCancelableError();
            }
            new TaskUpdater(context, eventQueue).cancel();
        }
    }
}

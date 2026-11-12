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
public final class SeniorEngineerAgentExecutorProducer {

    private static final String TRIAGE_MARKER = "[TRIAGE_FINDINGS]";

    private final SeniorEngineerAgent seniorEngineerAgent;

    public SeniorEngineerAgentExecutorProducer(SeniorEngineerAgent seniorEngineerAgent) {
        this.seniorEngineerAgent = seniorEngineerAgent;
    }

    @Produces
    public AgentExecutor agentExecutor() {
        return new SeniorEngineerAgentExecutor(seniorEngineerAgent);
    }

    private static final class SeniorEngineerAgentExecutor implements AgentExecutor {

        private final SeniorEngineerAgent agent;

        private SeniorEngineerAgentExecutor(final SeniorEngineerAgent agent) {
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
            final int markerIndex = input.indexOf(TRIAGE_MARKER);
            final String alert;
            final String triage;
            if (markerIndex < 0) {
                alert = input;
                triage = "no triage findings supplied";
            } else {
                alert = input.substring(0, markerIndex).trim();
                triage = input.substring(markerIndex + TRIAGE_MARKER.length()).trim();
            }

            final String response = agent.deepDebug(alert, triage);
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

package nl.petereijgermans.travel;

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
public final class TravelGuardianAgentExecutorProducer {

    private final TravelGuardianAgent travelGuardianAgent;

    public TravelGuardianAgentExecutorProducer(TravelGuardianAgent travelGuardianAgent) {
        this.travelGuardianAgent = travelGuardianAgent;
    }

    @Produces
    public AgentExecutor agentExecutor() {
        return new TravelGuardianAgentExecutor(travelGuardianAgent);
    }

    private static final class TravelGuardianAgentExecutor implements AgentExecutor {

        private final TravelGuardianAgent agent;

        private TravelGuardianAgentExecutor(final TravelGuardianAgent agent) {
            this.agent = agent;
        }

        @Override
        public void execute(final RequestContext context, final EventQueue eventQueue) throws JSONRPCError {
            final TaskUpdater updater = new TaskUpdater(context, eventQueue);
            if (context.getTask() == null) {
                updater.submit();
            }
            updater.startWork();

            final String plan = extractTextFromMessage(context.getMessage());
            final String validation = agent.validateBudget(plan, plan);
            final String adjustments = agent.suggestAdjustments(plan, plan, validation);
            final String response = """
                    Validation:
                    %s

                    Adjustments:
                    %s
                    """.formatted(validation, adjustments);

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

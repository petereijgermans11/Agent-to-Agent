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
public final class TravelExperienceAgentExecutorProducer {

    private final TravelExperienceAgent travelExperienceAgent;

    public TravelExperienceAgentExecutorProducer(TravelExperienceAgent travelExperienceAgent) {
        this.travelExperienceAgent = travelExperienceAgent;
    }

    @Produces
    public AgentExecutor agentExecutor() {
        return new TravelExperienceAgentExecutor(travelExperienceAgent);
    }

    private static final class TravelExperienceAgentExecutor implements AgentExecutor {

        private final TravelExperienceAgent agent;

        private TravelExperienceAgentExecutor(final TravelExperienceAgent agent) {
            this.agent = agent;
        }

        @Override
        public void execute(final RequestContext context, final EventQueue eventQueue) throws JSONRPCError {
            final TaskUpdater updater = new TaskUpdater(context, eventQueue);
            if (context.getTask() == null) {
                updater.submit();
            }
            updater.startWork();

            final String research = extractTextFromMessage(context.getMessage());
            final String experience = executeStep(
                    "BRIEF",
                    () -> agent.summarizeExperience(research),
                    "Experience brief unavailable from model. Suggested fallback: stay near conference area and prioritize walkable neighborhoods.");
            final String events = executeStep(
                    "EVENTS",
                    () -> agent.suggestEvents(research, experience),
                    "Events unavailable from model. Suggested fallback: one food hall visit, one jazz/live music venue, and one evening cinema.");
            final String itinerary = executeStep(
                    "ITINERARY",
                    () -> agent.buildItinerary(research, experience, events),
                    "Itinerary unavailable from model. Suggested fallback: assign morning conference blocks and evening activities across 4 days.");
            final String response = """
                    [BRIEF]
                    %s

                    [EVENTS]
                    %s

                    [ITINERARY]
                    %s
                    """.formatted(experience, events, itinerary);

            updater.addArtifact(List.of(new TextPart(response, null)), null, null, null);
            updater.complete();
        }

        private String executeStep(String step, StepCall call, String fallback) {
            try {
                String value = call.invoke();
                if (value == null || value.isBlank()) {
                    return "[ERROR] " + step + " returned empty output.\n" + fallback;
                }
                return value;
            } catch (RuntimeException e) {
                return "[ERROR] " + step + " failed: " + e.getMessage() + "\n" + fallback;
            }
        }

        @FunctionalInterface
        private interface StepCall {
            String invoke();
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

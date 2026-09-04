package nl.petereijgermans.warroom.api;

import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.subscription.MultiEmitter;
import jakarta.annotation.PreDestroy;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import nl.petereijgermans.warroom.domain.IncidentEvent;
import nl.petereijgermans.warroom.orchestration.WarRoomOrchestrator;
import org.jboss.resteasy.reactive.RestQuery;
import org.jboss.resteasy.reactive.RestStreamElementType;

/// Streams one incident war room run to the browser as server-sent events.
///
/// The orchestration itself is blocking, so it runs on a virtual thread while the
/// event loop stays free to push events.
@Path("/api/incident")
public class IncidentStreamResource {

    private final WarRoomOrchestrator orchestrator;
    private final DefaultAlert defaultAlert;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public IncidentStreamResource(WarRoomOrchestrator orchestrator, DefaultAlert defaultAlert) {
        this.orchestrator = orchestrator;
        this.defaultAlert = defaultAlert;
    }

    @GET
    @Path("/stream")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    public Multi<IncidentEvent> stream(@RestQuery String alert) {
        String payload = alert == null || alert.isBlank() ? defaultAlert.text() : alert;
        return Multi.createFrom().<IncidentEvent>emitter(emitter ->
                executor.execute(() -> runAndComplete(payload, emitter)));
    }

    private void runAndComplete(String alert, MultiEmitter<? super IncidentEvent> emitter) {
        try {
            orchestrator.run(alert, emitter::emit);
        } finally {
            emitter.complete();
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}

package nl.petereijgermans.travel;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import io.quarkiverse.langchain4j.RegisterAiService;
import jakarta.enterprise.context.ApplicationScoped;

@RegisterAiService
@SystemMessage("""
        You are TravelResearch, the first agent in an A2A travel-planning chain.
        Persona: Researcher — analytical, precise, and evidence-first.
        Work for the exact destination and budget in the user request.
        Never replace the requested city with Lisbon or any other default city.
        Return concise, concrete, human-readable text.
        """)
@ApplicationScoped
public interface TravelResearchAgent {

    @UserMessage("""
            Extract the travel requirements from this request:
            {request}

            Return:
            - destination
            - budget in EUR
            - trip length
            - month
            - special preferences
            """)
    String extractRequirements(@V("request") String request);

    @UserMessage("""
            Based on these requirements:
            {requirements}

            And the original request:
            {request}

            Suggest 3 realistic flight options from Amsterdam.
            Include airline, route, estimated price in EUR, and a recommendation.
            """)
    String suggestFlights(@V("request") String request, @V("requirements") String requirements);

    @UserMessage("""
            Based on these requirements:
            {requirements}

            Flight context:
            {flights}

            And the original request:
            {request}

            Suggest 3 realistic hotels near the city center or conference area.
            Include name, price per night in EUR, rating, and recommendation.
            """)
    String suggestHotels(@V("request") String request, @V("requirements") String requirements, @V("flights") String flights);
}

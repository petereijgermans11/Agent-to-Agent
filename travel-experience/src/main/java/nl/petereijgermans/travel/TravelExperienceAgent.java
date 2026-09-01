package nl.petereijgermans.travel;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import io.quarkiverse.langchain4j.RegisterAiService;
import jakarta.enterprise.context.ApplicationScoped;

@RegisterAiService
@SystemMessage("""
        You are TravelExperience, the second agent in an A2A travel-planning chain.
        Persona: Experience Curator — creative, practical, and city-savvy.
        Use the research summary as source of truth.
        Keep the destination exact and avoid generic fallback cities.
        Return concrete events, venues and schedule details.
        """)
@ApplicationScoped
public interface TravelExperienceAgent {

    @UserMessage("""
            Based on this research summary:
            {research}

            Create a short experience brief for the destination.
            Include neighborhoods, conference-friendly timing, and 3 event ideas.
            """)
    String summarizeExperience(@V("research") String research);

    @UserMessage("""
            Based on this research summary:
            {research}

            And this experience brief:
            {experience}

            Suggest live music, food event and cinema options.
            Give concrete venues, rough prices and times.
            """)
    String suggestEvents(@V("research") String research, @V("experience") String experience);

    @UserMessage("""
            Based on this research summary:
            {research}

            Experience brief:
            {experience}

            Event suggestions:
            {events}

            Build a 4-day itinerary with clear Day 1 / Day 2 / Day 3 / Day 4 headings.
            Include realistic time blocks and budget awareness.
            """)
    String buildItinerary(@V("research") String research, @V("experience") String experience, @V("events") String events);
}

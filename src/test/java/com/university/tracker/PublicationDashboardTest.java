package com.university.tracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;

class PublicationDashboardTest {

    @Test
    void statisticsAreDerivedFromStoredPublications() {
        PublicationRepository repository = org.mockito.Mockito.mock(PublicationRepository.class);
        when(repository.count()).thenReturn(2L);
        when(repository.sumCitations()).thenReturn(12L);
        when(repository.countDistinctJournals()).thenReturn(1L);
        when(repository.findAllNonBlankAuthors()).thenReturn(List.of(
                "Ada Author, Ben Researcher",
                "Ada Author"));

        PublicationService service = new PublicationService(repository,
                org.mockito.Mockito.mock(OpenAlexClient.class));

        PublicationService.DashboardStatistics statistics = service.statistics();

        assertEquals(2, statistics.publications());
        assertEquals(2, statistics.researchers());
        assertEquals(12, statistics.citations());
        assertEquals(1, statistics.journals());
    }
}

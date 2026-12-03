package com.university.tracker;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;
import java.util.Optional;

public interface PublicationRepository extends JpaRepository<Publication, Long>, JpaSpecificationExecutor<Publication> {

    boolean existsByDoi(String doi);

    boolean existsByTitleAndYear(String title, int year);

    Optional<Publication> findByDoi(String doi);

    Optional<Publication> findByTitleAndYear(String title, int year);

    long countByDepartment(String department);

    long countByDepartmentIsNull();

    @org.springframework.transaction.annotation.Transactional
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("update Publication p set p.department = :department where p.id = :id")
    int assignDepartment(long id, String department);

    @org.springframework.data.jpa.repository.Query("select coalesce(sum(p.citations), 0) from Publication p")
    long sumCitations();

    @org.springframework.data.jpa.repository.Query(
            "select count(distinct trim(p.journal)) from Publication p where p.journal is not null and trim(p.journal) <> ''")
    long countDistinctJournals();

    @org.springframework.data.jpa.repository.Query(
            "select p.authors from Publication p where p.authors is not null and trim(p.authors) <> ''")
    List<String> findAllNonBlankAuthors();
}

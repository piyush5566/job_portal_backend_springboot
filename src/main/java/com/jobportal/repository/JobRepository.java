package com.jobportal.repository;

import com.jobportal.model.Job;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {
    @Query("SELECT j FROM Job j WHERE " +
           "(:company IS NULL OR :company = '' OR (j.company IS NOT NULL AND LOWER(j.company) = LOWER(:company))) AND " +
           "(:location IS NULL OR :location = '' OR (j.location IS NOT NULL AND LOWER(j.location) = LOWER(:location))) AND " +
           "(:type IS NULL OR :type = '' OR (j.type IS NOT NULL AND LOWER(j.type) = LOWER(:type)))")
    List<Job> findByFilters(@Param("company") String company, 
                            @Param("location") String location, 
                            @Param("type") String type);
}

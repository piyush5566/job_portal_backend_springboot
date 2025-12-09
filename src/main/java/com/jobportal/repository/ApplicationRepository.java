package com.jobportal.repository;

import com.jobportal.model.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationRepository extends JpaRepository<Application, Long> {
    @Query("SELECT a FROM Application a WHERE a.user.id = :userId")
    List<Application> findByUserId(@Param("userId") Long userId);
    
    @Query("SELECT a FROM Application a JOIN a.job j WHERE j.company = :company")
    List<Application> findByJobCompany(@Param("company") String company);
    
    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM Application a WHERE a.user.id = :userId AND a.job.id = :jobId")
    boolean existsByUserIdAndJobId(@Param("userId") Long userId, @Param("jobId") Long jobId);
}

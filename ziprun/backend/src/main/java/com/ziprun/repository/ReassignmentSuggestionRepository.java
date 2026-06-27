package com.ziprun.repository;

import com.ziprun.domain.ReassignmentSuggestion;
import com.ziprun.domain.SuggestionStatus;
import com.ziprun.domain.TriggerReason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReassignmentSuggestionRepository extends JpaRepository<ReassignmentSuggestion, Long> {
    List<ReassignmentSuggestion> findByStatus(SuggestionStatus status);
    List<ReassignmentSuggestion> findByOrderIdAndStatus(String orderId, SuggestionStatus status);
    List<ReassignmentSuggestion> findByOrderIdAndStatusAndTriggerReason(String orderId, SuggestionStatus status, TriggerReason triggerReason);
    Optional<ReassignmentSuggestion> findFirstByOrderIdAndStatusOrderByCreatedAtDesc(String orderId, SuggestionStatus status);
}

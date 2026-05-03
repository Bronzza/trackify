package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.GoalTransactionMapping
import com.bananaleaf.childcare.trackify.model.entity.GoalTransactionMappingId
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.Optional

@Repository
interface GoalTransactionMappingRepository : JpaRepository<GoalTransactionMapping, GoalTransactionMappingId> {

    @Query("SELECT m FROM GoalTransactionMapping m WHERE m.goal.id = :goalId")
    fun findByGoalId(@Param("goalId") goalId: Long): List<GoalTransactionMapping>

    @Query("SELECT m FROM GoalTransactionMapping m WHERE m.goal.id = :goalId AND m.transaction.id = :transactionId")
    fun findByGoalIdAndTransactionId(
        @Param("goalId") goalId: Long,
        @Param("transactionId") transactionId: Long
    ): Optional<GoalTransactionMapping>

    @Modifying
    @Transactional
    @Query("DELETE FROM GoalTransactionMapping m WHERE m.goal.id = :goalId AND m.transaction.id = :transactionId")
    fun deleteByGoalIdAndTransactionId(
        @Param("goalId") goalId: Long,
        @Param("transactionId") transactionId: Long
    )
}

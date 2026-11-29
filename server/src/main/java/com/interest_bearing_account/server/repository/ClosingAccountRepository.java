package com.interest_bearing_account.server.repository;

import com.interest_bearing_account.server.entity.ClosingAccount;
import com.interest_bearing_account.server.entity.ClosingAccountId;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ClosingAccountRepository extends JpaRepository<ClosingAccount, ClosingAccountId> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from ClosingAccount m where m.id=:id")
    Optional<ClosingAccount> findLocked(@Param("id") ClosingAccountId id);

    @Query("""
                select m.id.accountId from ClosingAccount m 
                where m.id.date = :date 
                and m.processed = false 
                order by m.id.accountId """)
    List<String> findPending(@Param("date") LocalDate date, Pageable pageable);

    @Modifying(flushAutomatically = true)
    @Query(value = "INSERT INTO fechamento_conta(data,conta_id,processada) SELECT :date,id,FALSE FROM conta", nativeQuery = true)
    int captureAccounts(@Param("date") LocalDate date);
}

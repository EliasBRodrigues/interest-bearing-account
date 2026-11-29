package com.interest_bearing_account.server.domain;

import com.interest_bearing_account.server.entity.ClosingAccountId;
import com.interest_bearing_account.server.entity.DailyClosing;
import com.interest_bearing_account.server.entity.LedgerEntry;
import com.interest_bearing_account.server.entity.utils.Money;
import com.interest_bearing_account.server.exception.ApiException;
import com.interest_bearing_account.server.repository.*;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class ClosingService {

    @Autowired
    private Clock clock;

    @Autowired
    private ClosingRepository closingRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ConfigurationRepository configurationsRepository;

    @Autowired
    private ClosingAccountRepository closingAccountRepository;

    @Autowired
    private EntryRepository entryRepository;

    @Autowired
    private TransactionTemplate tx;

    public record Closing(String status, long contasProcessadas) {}

    private final ReentrantLock execution = new ReentrantLock(true);
    private record Start(boolean completed, BigDecimal rate) {}

    private final boolean automatic;

    public ClosingService(@Value("${app.fechamento-automatico}") boolean automatic) {
        this.automatic = automatic;
    }

    @Transactional(readOnly = true)
    public Closing get(LocalDate date) {
        DailyClosing closing =
                closingRepository
                        .findById(date)
                        .orElseThrow(() -> new ApiException(
                                404,
                                "FECHAMENTO_NAO_ENCONTRADO",
                                "Esta data ainda não foi processada."));
        return new Closing(closing.getStatus(), closing.getProcessedAccounts());
    }


    public Closing run(LocalDate date) {
        if (date.isAfter(LocalDate.now(clock)))
            throw new ApiException(422, "DATA_FUTURA", "O fechamento não aceita uma data futura.");
        execution.lock();
        try {
            Start start =
                    tx.execute(
                            status -> {
                                BigDecimal rate = configurationsRepository.findLocked().orElseThrow().getTaxaDiaria();
                                DailyClosing existing = closingRepository.findById(date).orElse(null);
                                if (existing != null && "CONCLUIDO".equals(existing.getStatus()))
                                    return new Start(true, rate);
                                if (existing == null) {
                                    closingRepository.saveAndFlush(new DailyClosing(date, OffsetDateTime.now(clock)));
                                    closingAccountRepository.captureAccounts(date);
                                } else existing.resume();
                                return new Start(false, rate);
                            });
            if (start.completed()) return get(date);
            try {
                while (true) {
                    var ids = closingAccountRepository.findPending(date, PageRequest.of(0, 200));
                    if (ids.isEmpty()) break;
                    for (String id : ids) process(date, id, start.rate());
                }
                tx.executeWithoutResult(
                        s -> closingRepository.findById(date).orElseThrow().complete(OffsetDateTime.now(clock)));
                return get(date);
            } catch (RuntimeException e) {
                tx.executeWithoutResult(s -> closingRepository.findById(date).orElseThrow().fail());
                throw e;
            }
        } finally {
            execution.unlock();
        }
    }


    private void process(LocalDate date, String id, BigDecimal rate) {
        tx.executeWithoutResult(
                status -> {
                    var account = accountRepository.findLockedById(id).orElseThrow();
                    var marker = closingAccountRepository.findLocked(new ClosingAccountId(date, id)).orElseThrow();
                    if (marker.isProcessed()) return;
                    BigDecimal interest = Money.interest(account.getSaldo(), rate);
                    if (interest.signum() > 0) {
                        BigDecimal next = account.getSaldo().add(interest);
                        Money.checkBalance(next);
                        account.changeBalance(next);
                        entryRepository.save(
                                new LedgerEntry(account, "JUROS", interest, OffsetDateTime.now(clock), date));
                    }
                    marker.finish(rate, interest);
                    closingRepository.incrementProcessed(date);
                });
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "America/Sao_Paulo")
    public void automaticClosing() {
        if (!automatic) return;
        try {
            run(LocalDate.now(clock).minusDays(1));
        } catch (RuntimeException e) {
            LoggerFactory.getLogger(ClosingService.class)
                    .error("Falha no fechamento automático; a data pode ser reprocessada pelo endpoint.", e);
        }
    }
}

package com.interest_bearing_account.server.domain;

import com.interest_bearing_account.server.exception.ApiException;
import com.interest_bearing_account.server.repository.ConfigurationRepository;
import com.interest_bearing_account.server.repository.RateRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class RateService {

    @Autowired
    private RateRepository rateRepository;

    @Autowired
    private ConfigurationRepository configurationRepository;

    public record Rate(String taxaDiaria) {}

    @Transactional(readOnly = true)
    public Rate get() {
        BigDecimal rate = rateRepository.findById(1).orElseThrow().getTaxaDiaria();
        if (rate == null)
            throw new ApiException(404, "TAXA_NAO_DEFINIDA", "Nenhuma taxa diária foi definida.");
        return view(rate);
    }

    @Transactional
    public Rate set(Object raw) {
        if (!(raw instanceof String value)
                || value.length() > 20
                || !value.matches("[0-9]+(\\.[0-9]{1,10})?")) throw invalid();
        BigDecimal rate = new BigDecimal(value);
        if (rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0) throw invalid();
        configurationRepository.findLocked().orElseThrow().changeRate(rate);
        return view(rate);
    }

    private Rate view(BigDecimal rate) {
        return new Rate(rate.stripTrailingZeros().toPlainString());
    }

    private ApiException invalid() {
        return new ApiException(
                422, "TAXA_INVALIDA", "Informe uma taxa decimal de 0 a 1, como string, com até 10 casas.");
    }
}

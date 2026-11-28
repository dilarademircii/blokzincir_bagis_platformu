package com.proje.blokzincirbagisplatformu.service;

import org.web3j.protocol.core.methods.response.Log;

import java.util.List;

public interface BlockchainEventIngestionService {

    void kaydetVeIlerle(
            Long chainId, List<Log> logs, long tarananSonBlok);

    void canonicalDurumunuUzlastir(Long chainId, long blokNumarasi,
                                   String canonicalHash);
}

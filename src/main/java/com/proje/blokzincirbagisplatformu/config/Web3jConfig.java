
package com.proje.blokzincirbagisplatformu.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.http.HttpService;
import okhttp3.OkHttpClient;

import java.util.concurrent.TimeUnit;

@Configuration
public class Web3jConfig {

    @Value("${blockchain.rpc-url}")
    private String rpcUrl;

    @Value("${blockchain.rpc-connect-timeout-ms:5000}")
    private long connectTimeoutMs;

    @Value("${blockchain.rpc-read-timeout-ms:15000}")
    private long readTimeoutMs;

    @Value("${blockchain.rpc-write-timeout-ms:15000}")
    private long writeTimeoutMs;

    @Bean
    public Web3j web3j() {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(connectTimeoutMs, TimeUnit.MILLISECONDS)
                .readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
                .writeTimeout(writeTimeoutMs, TimeUnit.MILLISECONDS)
                .build();
        return Web3j.build(new HttpService(rpcUrl, client));
    }
}

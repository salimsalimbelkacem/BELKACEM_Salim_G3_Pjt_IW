package com.revisia.ai.service;

import java.io.IOException;

@FunctionalInterface
public interface TokenConsumer {

    void accept(String token) throws IOException;
}

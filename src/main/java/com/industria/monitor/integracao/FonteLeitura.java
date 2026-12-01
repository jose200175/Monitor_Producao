package com.industria.monitor.integracao;

import java.io.IOException;

@FunctionalInterface
public interface FonteLeitura<T> {

	T ler() throws IOException;
}

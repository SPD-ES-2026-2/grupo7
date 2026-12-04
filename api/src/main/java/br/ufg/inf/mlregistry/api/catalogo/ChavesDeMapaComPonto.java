package br.ufg.inf.mlregistry.api.catalogo;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.data.mongodb.core.convert.MappingMongoConverter;
import org.springframework.stereotype.Component;

/**
 * Deixa o conversor do Spring Data gravar chaves de mapa com ponto, como {@code learning.rate} em
 * {@code parametros} ou {@code val.auc} em {@code metricasResumo}. O MongoDB aceita pontos em nomes
 * de campo desde a versão 5.0; sem isso, o Spring Data recusa a gravação e a API responderia 500.
 */
@Component
public class ChavesDeMapaComPonto implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(Object bean, String nome) {
        if (bean instanceof MappingMongoConverter conversor) {
            conversor.preserveMapKeys(true);
        }
        return bean;
    }
}

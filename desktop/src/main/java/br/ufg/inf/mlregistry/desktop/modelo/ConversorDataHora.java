package br.ufg.inf.mlregistry.desktop.modelo;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Guarda datas como texto ISO-8601, o formato definido para as colunas de data do SQLite.
 */
@Converter
public class ConversorDataHora implements AttributeConverter<LocalDateTime, String> {

    @Override
    public String convertToDatabaseColumn(LocalDateTime valor) {
        return valor == null ? null : valor.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }

    @Override
    public LocalDateTime convertToEntityAttribute(String coluna) {
        return coluna == null ? null : LocalDateTime.parse(coluna);
    }
}

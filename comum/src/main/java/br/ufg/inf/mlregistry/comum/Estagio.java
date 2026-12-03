package br.ufg.inf.mlregistry.comum;

/**
 * Estágio de uma versão de modelo no catálogo.
 *
 * <p>As transições permitidas seguem o diagrama de estados da seção 4.5 do relatório:
 * NENHUM vai para STAGING ou ARCHIVED, STAGING vai para PRODUCTION ou ARCHIVED,
 * PRODUCTION vai para ARCHIVED, e ARCHIVED é final.
 */
public enum Estagio {
    NENHUM,
    STAGING,
    PRODUCTION,
    ARCHIVED;

    /**
     * Diz se uma versão neste estágio pode passar para o destino informado.
     *
     * @param destino estágio desejado; {@code null} nunca é permitido
     * @return {@code true} se a transição está no diagrama de estados
     */
    public boolean podeIrPara(Estagio destino) {
        return switch (this) {
            case NENHUM -> destino == STAGING || destino == ARCHIVED;
            case STAGING -> destino == PRODUCTION || destino == ARCHIVED;
            case PRODUCTION -> destino == ARCHIVED;
            case ARCHIVED -> false;
        };
    }
}

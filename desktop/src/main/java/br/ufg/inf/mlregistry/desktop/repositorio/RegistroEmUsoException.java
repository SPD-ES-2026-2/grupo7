package br.ufg.inf.mlregistry.desktop.repositorio;

/**
 * O registro não pode ser removido porque outro ainda depende dele, como um dataset usado por
 * uma execução ({@code ON DELETE RESTRICT}).
 */
public class RegistroEmUsoException extends RuntimeException {

    public RegistroEmUsoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

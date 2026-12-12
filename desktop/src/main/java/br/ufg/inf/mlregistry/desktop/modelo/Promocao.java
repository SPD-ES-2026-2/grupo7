package br.ufg.inf.mlregistry.desktop.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Promoção de uma execução a versão do catálogo. Guarda o evento completo antes da publicação
 * (caixa de saída transacional, seção 4.2), para que ele possa ser reenviado com o mesmo id.
 */
@Entity
@Table(name = "promocao")
public class Promocao {

    // O SQLite exige INTEGER (e não BIGINT) para a chave com AUTOINCREMENT; o Java continua com Long.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JdbcTypeCode(SqlTypes.INTEGER)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "execucao_id", nullable = false, unique = true)
    private Execucao execucao;

    @Column(name = "evento_id", nullable = false, unique = true)
    private String eventoId;

    @Column(name = "evento_json", nullable = false)
    private String eventoJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusPromocao status;

    @Column(name = "versao_id_catalogo")
    private String versaoIdCatalogo;

    @Column(name = "estagio_catalogo")
    private String estagioCatalogo;

    @Convert(converter = ConversorDataHora.class)
    @Column(name = "criada_em", nullable = false)
    private LocalDateTime criadaEm;

    /** Exigido pelo JPA. */
    protected Promocao() {
    }

    /** Cria a promoção como PENDENTE, ainda sem retorno do catálogo. */
    public Promocao(Execucao execucao, String eventoId, String eventoJson, LocalDateTime criadaEm) {
        this.execucao = Objects.requireNonNull(execucao, "execucao");
        this.eventoId = Objects.requireNonNull(eventoId, "eventoId");
        this.eventoJson = Objects.requireNonNull(eventoJson, "eventoJson");
        this.status = StatusPromocao.PENDENTE;
        this.criadaEm = Objects.requireNonNull(criadaEm, "criadaEm");
    }

    /** Registra que algum assinante recebeu o evento. */
    public void marcarEnviada() {
        status = StatusPromocao.ENVIADO;
    }

    /**
     * Grava a versão e o estágio que a execução ganhou no catálogo. Uma versão no catálogo prova
     * que o evento chegou ao integrador, então a promoção passa a ENVIADO.
     *
     * @return se a versão, o estágio ou a situação mudaram
     */
    public boolean registrarNoCatalogo(String versaoId, String estagio) {
        boolean mudou = status != StatusPromocao.ENVIADO || !Objects.equals(versaoIdCatalogo, versaoId)
                || !Objects.equals(estagioCatalogo, estagio);
        status = StatusPromocao.ENVIADO;
        versaoIdCatalogo = versaoId;
        estagioCatalogo = estagio;
        return mudou;
    }

    public Long getId() {
        return id;
    }

    public Execucao getExecucao() {
        return execucao;
    }

    public String getEventoId() {
        return eventoId;
    }

    public String getEventoJson() {
        return eventoJson;
    }

    public StatusPromocao getStatus() {
        return status;
    }

    public String getVersaoIdCatalogo() {
        return versaoIdCatalogo;
    }

    public String getEstagioCatalogo() {
        return estagioCatalogo;
    }

    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }
}

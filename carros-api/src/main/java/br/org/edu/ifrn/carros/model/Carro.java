package br.org.edu.ifrn.carros.model;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "carro")
public class Carro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Colunas novas sao opcionais no banco para preservar carros cadastrados antes;
    // a obrigatoriedade e validada em CarroRequest.
    @Column(length = 80)
    private String marca;

    @Column(nullable = false, length = 120)
    private String modelo;

    // Mantem a coluna "ano" original (ano de fabricacao).
    @Column(name = "ano", nullable = false)
    private Integer anoFabricacao;

    private Integer anoModelo;

    @Column(length = 40)
    private String cor;

    private Integer quilometragem;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Combustivel combustivel;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private Cambio cambio;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal preco;

    @Column(length = 1000)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) not null default 'DISPONIVEL'")
    private StatusCarro status = StatusCarro.DISPONIVEL;

    // Nome do arquivo da foto principal (o arquivo fica no diretorio de uploads, nunca no banco).
    @Column(length = 100)
    private String fotoPrincipal;

    // Exclusao logica: o registro continua no banco.
    @Column(nullable = false, columnDefinition = "boolean not null default false")
    private boolean excluido = false;

    // Identifica os veiculos de demonstracao (DEMO_CARS_ENABLED) para o inicializador nunca duplica-los,
    // nem recria um veiculo excluido, nem altera um veiculo vendido ou editado. Nulo nos demais veiculos.
    @Column(length = 40, unique = true)
    private String codigoDemo;

    protected Carro() {
    }

    public Carro(String marca, String modelo, Integer anoFabricacao, Integer anoModelo, String cor,
                 Integer quilometragem, Combustivel combustivel, Cambio cambio, BigDecimal preco,
                 String descricao, StatusCarro status) {
        atualizar(marca, modelo, anoFabricacao, anoModelo, cor, quilometragem, combustivel, cambio, preco, descricao);
        if (status != null) {
            this.status = status;
        }
    }

    public void atualizar(String marca, String modelo, Integer anoFabricacao, Integer anoModelo, String cor,
                          Integer quilometragem, Combustivel combustivel, Cambio cambio, BigDecimal preco,
                          String descricao) {
        this.marca = marca.trim();
        this.modelo = modelo.trim();
        this.anoFabricacao = anoFabricacao;
        this.anoModelo = anoModelo;
        this.cor = cor.trim();
        this.quilometragem = quilometragem;
        this.combustivel = combustivel;
        this.cambio = cambio;
        this.preco = preco;
        this.descricao = descricao == null || descricao.isBlank() ? null : descricao.trim();
    }

    public void alterarStatus(StatusCarro status) { this.status = status; }
    public void definirFoto(String fotoPrincipal) { this.fotoPrincipal = fotoPrincipal; }
    public void excluirLogicamente() { this.excluido = true; }
    public void marcarComoDemo(String codigo) { this.codigoDemo = codigo; }

    public Long getId() { return id; }
    public String getMarca() { return marca; }
    public String getModelo() { return modelo; }
    public Integer getAnoFabricacao() { return anoFabricacao; }
    public Integer getAnoModelo() { return anoModelo; }
    public String getCor() { return cor; }
    public Integer getQuilometragem() { return quilometragem; }
    public Combustivel getCombustivel() { return combustivel; }
    public Cambio getCambio() { return cambio; }
    public BigDecimal getPreco() { return preco; }
    public String getDescricao() { return descricao; }
    public StatusCarro getStatus() { return status; }
    public String getFotoPrincipal() { return fotoPrincipal; }
    public boolean isExcluido() { return excluido; }
}

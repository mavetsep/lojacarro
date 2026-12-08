package br.org.edu.ifrn.carros.config;

import br.org.edu.ifrn.carros.model.Cambio;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Combustivel;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.services.ArmazenamentoImagens;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;

/**
 * Veiculos de demonstracao (somente com DEMO_CARS_ENABLED=true). As fotos ficam DENTRO do JAR
 * (resources/demo/fotos) e, ao cadastrar o veiculo, sao copiadas para UPLOADS_DIR pelo mesmo
 * ArmazenamentoImagens usado nos uploads (mesmas validacoes). Nada e guardado como BLOB no banco.
 * Cada veiculo tem um codigoDemo: se ja existir um registro com esse codigo (mesmo vendido, editado
 * ou excluido logicamente) o inicializador nao faz nada, entao nao duplica, nao recria e nao desfaz vendas.
 */
@Component
@Order(3)
@ConditionalOnProperty(name = "app.demo.cars.enabled", havingValue = "true")
public class VeiculosDemoInicializador implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(VeiculosDemoInicializador.class);

    private record Demo(String codigo, String marca, String modelo, int ano, String cor, int km,
                        Combustivel combustivel, Cambio cambio, String preco, String descricao, String foto) {}

    private static final List<Demo> VEICULOS = List.of(
            new Demo("demo-peugeot-208", "Peugeot", "208", 2014, "Branco", 78000, Combustivel.FLEX, Cambio.MANUAL, "35900",
                    "Hatch compacto, 1.5 flex, ar-condicionado, direcao eletrica e vidros eletricos. Unico dono.", "peugeot.jpg"),
            new Demo("demo-chevrolet-corsa-classic", "Chevrolet", "Corsa Classic", 2012, "Prata", 112000, Combustivel.FLEX, Cambio.MANUAL, "24900",
                    "Sedan economico, 1.0 flex, ar-condicionado e direcao hidraulica. Revisoes em dia.", "classic.jpg"),
            new Demo("demo-nissan-sentra", "Nissan", "Sentra", 2012, "Preto", 98000, Combustivel.FLEX, Cambio.CVT, "34900",
                    "Sedan medio, 2.0 flex, cambio automatico CVT, bancos de couro e central multimidia.", "sentra.jpg"),
            new Demo("demo-toyota-corolla", "Toyota", "Corolla", 2020, "Branco", 42000, Combustivel.FLEX, Cambio.CVT, "109900",
                    "Sedan 2.0 flex, cambio automatico CVT, central multimidia, camera de re e controle de estabilidade.", "corolla.jpg"),
            new Demo("demo-ford-focus-hatch", "Ford", "Focus Hatch", 2018, "Cinza", 61000, Combustivel.FLEX, Cambio.AUTOMATICO, "65900",
                    "Hatch 2.0 flex automatico, sensor de estacionamento, ar digital e rodas de liga leve.", "fordfous.jpg"));

    private final CarroRepository carros;
    private final ArmazenamentoImagens armazenamento;

    public VeiculosDemoInicializador(CarroRepository carros, ArmazenamentoImagens armazenamento) {
        this.carros = carros;
        this.armazenamento = armazenamento;
    }

    @Override
    public void run(ApplicationArguments args) {
        int criados = 0;
        for (Demo d : VEICULOS) {
            if (carros.existsByCodigoDemo(d.codigo())) continue;
            String arquivoFoto = armazenamento.salvar(lerFoto(d.foto()));
            try {
                Carro carro = new Carro(d.marca(), d.modelo(), d.ano(), d.ano(), d.cor(), d.km(), d.combustivel(),
                        d.cambio(), new BigDecimal(d.preco()), d.descricao(), StatusCarro.DISPONIVEL);
                carro.marcarComoDemo(d.codigo());
                carro.definirFoto(arquivoFoto);
                carros.save(carro);
                criados++;
            } catch (RuntimeException e) {
                armazenamento.remover(arquivoFoto);   // nao deixa foto orfa se o cadastro falhar
                throw e;
            }
        }
        log.info("Veiculos de demonstracao: {} criado(s), {} ja existiam.", criados, VEICULOS.size() - criados);
    }

    private static byte[] lerFoto(String nome) {
        try (InputStream in = new ClassPathResource("demo/fotos/" + nome).getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new IllegalStateException("Foto de demonstracao nao encontrada dentro do JAR: demo/fotos/" + nome, e);
        }
    }
}

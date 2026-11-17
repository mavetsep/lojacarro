package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.model.Carro;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CarroFotoService {

    private final CarroService carros;
    private final ArmazenamentoImagens armazenamento;

    public CarroFotoService(CarroService carros, ArmazenamentoImagens armazenamento) {
        this.carros = carros;
        this.armazenamento = armazenamento;
    }

    /** ADMIN: define a foto principal. A foto anterior e removida do disco. */
    @Transactional
    public Carro enviar(Long id, MultipartFile arquivo) {
        Carro carro = carros.buscarAtivo(id);
        String anterior = carro.getFotoPrincipal();
        carro.definirFoto(armazenamento.salvar(arquivo));
        carros.emitirEvento("CARRO_FOTO_ATUALIZADA", carro, "Foto principal atualizada");
        if (anterior != null) {
            armazenamento.remover(anterior);
        }
        return carro;
    }

    /** Publico, respeitando a mesma visibilidade da consulta do carro. */
    @Transactional(readOnly = true)
    public Foto buscar(Long id) {
        Carro carro = carros.buscar(id);
        if (carro.getFotoPrincipal() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Carro sem foto.");
        }
        return new Foto(armazenamento.carregar(carro.getFotoPrincipal()),
                ArmazenamentoImagens.tipoMime(carro.getFotoPrincipal()));
    }

    public record Foto(Resource arquivo, String tipo) {
    }
}

package com.mylvy.reflectoflow.BusinessLayer.quotePricing;

import com.mylvy.reflectoflow.DataLayer.quotePricing.FilmPriceRepository;
import com.mylvy.reflectoflow.DataLayer.quotePricing.LabourRateRepository;
import com.mylvy.reflectoflow.MappingLayer.quotePricing.FilmPriceResponseMapper;
import com.mylvy.reflectoflow.MappingLayer.quotePricing.LabourRateResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.FilmPriceResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.LabourRateResponseDTO;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class QuotePricingServiceImpl implements QuotePricingService {
    private final FilmPriceRepository filmPriceRepository;

    private final FilmPriceResponseMapper filmPriceResponseMapper;

    private final LabourRateResponseMapper labourRateResponseMapper;

    private final LabourRateRepository labourRateRepository;

    public QuotePricingServiceImpl(FilmPriceRepository filmPriceRepository, FilmPriceResponseMapper filmPriceResponseMapper, LabourRateResponseMapper labourRateResponseMapper, LabourRateRepository labourRateRepository) {
        this.filmPriceRepository = filmPriceRepository;
        this.filmPriceResponseMapper = filmPriceResponseMapper;
        this.labourRateResponseMapper = labourRateResponseMapper;
        this.labourRateRepository = labourRateRepository;
    }

    @Override
    public Flux<FilmPriceResponseDTO> getAllFilmPrices() {
        return filmPriceRepository.findAllByOrderByFilmTypeAsc()
                .map(filmPriceResponseMapper::toResponseDTO);
    }

    @Override
    public Mono<FilmPriceResponseDTO> getFilmPrice(String filmType) {
        return filmPriceRepository.findByFilmType(filmType)
                .map(filmPriceResponseMapper::toResponseDTO);
    }

    @Override
    public Mono<LabourRateResponseDTO> getLabourRate() {
        return labourRateRepository.findFirstBy()
                .map(labourRateResponseMapper::toResponseDTO);
    }
}

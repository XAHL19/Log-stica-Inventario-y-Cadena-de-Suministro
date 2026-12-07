package co.edu.unipacifico.logistica.inventario.web.dto;

/** Unidades que entraron y salieron en un mes ("2026-12"). Alimenta la gráfica del tablero. */
public record SerieMensualRespuesta(String mes, long entradas, long salidas) {
}

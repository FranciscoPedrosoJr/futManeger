package com.futmaneger.application.dto;

import jakarta.validation.constraints.NotNull;

public record EscolherClubeRequestDTO(@NotNull Long clubeId) {
}
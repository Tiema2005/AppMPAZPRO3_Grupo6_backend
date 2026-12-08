package com.mpazpro3.backend.service;

import com.mpazpro3.backend.dto.EstudianteResponse;

// Resultado interno: nunca devolver este objeto directamente por HTTP.
public record SesionAutenticada(EstudianteResponse estudiante, String huella) {}

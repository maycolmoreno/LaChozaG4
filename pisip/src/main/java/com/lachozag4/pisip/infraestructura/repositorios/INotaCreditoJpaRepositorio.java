package com.lachozag4.pisip.infraestructura.repositorios;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lachozag4.pisip.infraestructura.persistencia.jpa.NotaCreditoJpa;

public interface INotaCreditoJpaRepositorio extends JpaRepository<NotaCreditoJpa, Integer> {

	List<NotaCreditoJpa> findByIdfacturaOrderByIdnotaDesc(int idfactura);

	List<NotaCreditoJpa> findByFechaEmisionBetweenOrderByIdnotaDesc(LocalDateTime desde, LocalDateTime hasta);
}

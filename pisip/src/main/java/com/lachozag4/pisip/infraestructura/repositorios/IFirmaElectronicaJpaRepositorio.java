package com.lachozag4.pisip.infraestructura.repositorios;

import org.springframework.data.jpa.repository.JpaRepository;

import com.lachozag4.pisip.infraestructura.persistencia.jpa.FirmaElectronicaJpa;

public interface IFirmaElectronicaJpaRepositorio extends JpaRepository<FirmaElectronicaJpa, Integer> {
}

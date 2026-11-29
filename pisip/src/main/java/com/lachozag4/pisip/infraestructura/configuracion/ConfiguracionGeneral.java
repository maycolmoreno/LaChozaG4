package com.lachozag4.pisip.infraestructura.configuracion;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.lachozag4.pisip.aplicacion.casosuso.entradas.ICajaUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.ICategoriaUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IClienteUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IComedorUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.ICuentaUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IMesaUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPagoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPedidoDetalleUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IPedidoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IProductoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IReporteUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IUsuarioUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.impl.CajaUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.CategoriaUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.ClienteUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.ComedorUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.FacturaUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IFacturaUseCase;
import com.lachozag4.pisip.dominio.repositorios.IFacturaRepositorio;
import com.lachozag4.pisip.dominio.servicios.IServicioSri;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.FacturaRepositorioImpl;
import com.lachozag4.pisip.infraestructura.repositorios.IFacturaJpaRepositorio;
import com.lachozag4.pisip.infraestructura.sri.ServicioSriImpl;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IAjustesFacturacionUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.impl.AjustesFacturacionUseCaseImpl;
import com.lachozag4.pisip.dominio.repositorios.IConfiguracionCorreoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IFirmaRepositorio;
import com.lachozag4.pisip.dominio.servicios.ICifrador;
import com.lachozag4.pisip.infraestructura.correo.CorreoConfigurable;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.ConfiguracionCorreoRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.FirmaRepositorioImpl;
import com.lachozag4.pisip.infraestructura.repositorios.IConfiguracionCorreoJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IFirmaElectronicaJpaRepositorio;
import com.lachozag4.pisip.infraestructura.seguridad.CifradorAesGcm;
import com.lachozag4.pisip.infraestructura.sri.RidePdfGenerador;
import com.lachozag4.pisip.infraestructura.correo.CorreoSmtp;
import com.lachozag4.pisip.dominio.servicios.IEnviadorCorreo;
import com.lachozag4.pisip.dominio.servicios.IGeneradorRide;
import com.lachozag4.pisip.dominio.servicios.IGeneradorRideNotaCredito;
import com.lachozag4.pisip.dominio.repositorios.INotaCreditoRepositorio;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.INotaCreditoUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.impl.NotaCreditoUseCaseImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.NotaCreditoRepositorioImpl;
import com.lachozag4.pisip.infraestructura.repositorios.INotaCreditoJpaRepositorio;
import com.lachozag4.pisip.aplicacion.casosuso.impl.DesgloseIvaUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.IDesgloseIvaUseCase;
import com.lachozag4.pisip.aplicacion.casosuso.impl.NegocioUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.entradas.INegocioUseCase;
import com.lachozag4.pisip.dominio.repositorios.INegocioRepositorio;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.NegocioRepositorioImpl;
import com.lachozag4.pisip.infraestructura.repositorios.INegocioJpaRepositorio;
import com.lachozag4.pisip.aplicacion.casosuso.impl.CuentaUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.MesaUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.PagoUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.PedidoDetalleUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.PedidoUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.ProductoUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.ReporteUseCaseImpl;
import com.lachozag4.pisip.aplicacion.casosuso.impl.UsuarioUseCaseImpl;
import com.lachozag4.pisip.aplicacion.servicios.GestionStockServicioImpl;
import com.lachozag4.pisip.aplicacion.servicios.PedidoHistorialService;
import com.lachozag4.pisip.dominio.entidades.Categoria;
import com.lachozag4.pisip.dominio.repositorios.ICajaTurnoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICategoriaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IClienteRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IComedorRepositorio;
import com.lachozag4.pisip.dominio.repositorios.ICuentaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IMesaRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPagoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoDetalleRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IPedidoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IProductoRepositorio;
import com.lachozag4.pisip.dominio.repositorios.IUsuarioRepositorio;
import com.lachozag4.pisip.dominio.servicios.IGestionStockServicio;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.CajaTurnoRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.CategoriaRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.ClienteRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.ComedorRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.CuentaRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.MesaRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.PagoRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.PedidoDetalleRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.PedidoRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.ProductoRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.adaptadores.UsuarioRepositorioImpl;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.ICategoriaJpaMapper;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.IClienteJpaMapper;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.IComedorJpaMapper;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.ICuentaJpaMapper;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.IMesaJpaMapper;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.IPedidoDetalleJpaMapper;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.IPedidoJpaMapper;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.IProductoJpaMapper;
import com.lachozag4.pisip.infraestructura.persistencia.mapeadores.IUsuarioJpaMapper;
import com.lachozag4.pisip.infraestructura.repositorios.ICajaTurnoJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.ICategoriaJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IClienteJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IComedorJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.ICuentaJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IMesaJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IPagoJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IPedidoDetalleJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IPedidoJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IProductoJpaRepositorio;
import com.lachozag4.pisip.infraestructura.repositorios.IUsuarioJpaRepositorio;

@Configuration
public class ConfiguracionGeneral {

@Bean
ICategoriaRepositorio categoriaRepositorio(ICategoriaJpaRepositorio jpaRepository, ICategoriaJpaMapper mapper) {
return new CategoriaRepositorioImpl(jpaRepository, mapper);
}

@Bean
ICategoriaUseCase categoriaUseCase(ICategoriaRepositorio repositorio) {
return new CategoriaUseCaseImpl(repositorio);
}

@Bean
IProductoRepositorio productoRepositorio(IProductoJpaRepositorio jpaRepository, IProductoJpaMapper mapper) {
return new ProductoRepositorioImpl(jpaRepository, mapper);
}

@Bean
IProductoUseCase productoUseCase(IProductoRepositorio repositorio, ICategoriaRepositorio categoriaRepositorio) {
return new ProductoUseCaseImpl(repositorio, categoriaRepositorio);
}

@Bean
IClienteRepositorio clienteRepositorio(IClienteJpaRepositorio jpaRepository, IClienteJpaMapper mapper) {
return new ClienteRepositorioImpl(jpaRepository, mapper);
}

@Bean
ICuentaRepositorio cuentaRepositorio(ICuentaJpaRepositorio jpaRepository, ICuentaJpaMapper mapper) {
return new CuentaRepositorioImpl(jpaRepository, mapper);
}

@Bean
IClienteUseCase clienteUseCase(IClienteRepositorio repositorio) {
return new ClienteUseCaseImpl(repositorio);
}

@Bean
ICuentaUseCase cuentaUseCase(ICuentaRepositorio repositorio, IPedidoRepositorio pedidoRepositorio,
IClienteRepositorio clienteRepositorio, IMesaRepositorio mesaRepositorio,
PedidoHistorialService historialService, IPagoRepositorio pagoRepositorio,
com.lachozag4.pisip.dominio.servicios.IGestionStockServicio stockServicio) {
return new CuentaUseCaseImpl(repositorio, pedidoRepositorio, clienteRepositorio, mesaRepositorio, historialService,
pagoRepositorio, stockServicio);
}

@Bean
IMesaRepositorio mesaRepositorio(IMesaJpaRepositorio jpaRepository, IMesaJpaMapper mapper) {
return new MesaRepositorioImpl(jpaRepository, mapper);
}

@Bean
IMesaUseCase mesaUseCase(IMesaRepositorio repositorio, ICuentaRepositorio cuentaRepositorio,
IPedidoRepositorio pedidoRepositorio) {
return new MesaUseCaseImpl(repositorio, cuentaRepositorio, pedidoRepositorio);
}

@Bean
IComedorRepositorio comedorRepositorio(IComedorJpaRepositorio jpaRepository, IComedorJpaMapper mapper) {
return new ComedorRepositorioImpl(jpaRepository, mapper);
}

@Bean
IComedorUseCase comedorUseCase(IComedorRepositorio repositorio) {
return new ComedorUseCaseImpl(repositorio);
}

@Bean
IDesgloseIvaUseCase desgloseIvaUseCase(ICuentaRepositorio cuentaRepositorio, IPedidoRepositorio pedidoRepositorio) {
return new DesgloseIvaUseCaseImpl(cuentaRepositorio, pedidoRepositorio);
}

@Bean
IFacturaRepositorio facturaRepositorio(IFacturaJpaRepositorio jpaRepository) {
return new FacturaRepositorioImpl(jpaRepository);
}

@Bean
ICifrador cifrador(@org.springframework.beans.factory.annotation.Value("${app.clave-maestra.ruta:}") String ruta,
@org.springframework.beans.factory.annotation.Value("${app.clave-maestra.valor:}") String valor) {
java.nio.file.Path archivo = ruta == null || ruta.isBlank()
? java.nio.file.Path.of(System.getProperty("user.home"), ".lachoza", "clave-maestra.key") : java.nio.file.Path.of(ruta.trim());
return new CifradorAesGcm(archivo, valor);
}

@Bean
IFirmaRepositorio firmaRepositorio(IFirmaElectronicaJpaRepositorio jpaRepository) {
return new FirmaRepositorioImpl(jpaRepository);
}

@Bean
IConfiguracionCorreoRepositorio configuracionCorreoRepositorio(IConfiguracionCorreoJpaRepositorio jpaRepository) {
return new ConfiguracionCorreoRepositorioImpl(jpaRepository);
}

@Bean
IServicioSri servicioSri(IFirmaRepositorio firmaRepositorio, ICifrador cifrador,
@org.springframework.beans.factory.annotation.Value("${sri.firma.ruta:}") String ruta,
@org.springframework.beans.factory.annotation.Value("${sri.firma.clave:}") String clave,
@org.springframework.beans.factory.annotation.Value("${sri.tiempo-espera-segundos:20}") int segundos) {
return new ServicioSriImpl(firmaRepositorio, cifrador, ruta, clave, java.time.Duration.ofSeconds(segundos));
}

@Bean
IAjustesFacturacionUseCase ajustesFacturacionUseCase(IFirmaRepositorio firmaRepositorio,
IConfiguracionCorreoRepositorio correoRepositorio, ICifrador cifrador, IServicioSri servicioSri,
IEnviadorCorreo enviadorCorreo, INegocioRepositorio negocioRepositorio) {
return new AjustesFacturacionUseCaseImpl(firmaRepositorio, correoRepositorio, cifrador, servicioSri, enviadorCorreo,
negocioRepositorio);
}

@Bean
IFacturaUseCase facturaUseCase(ICuentaRepositorio cuentaRepositorio, IPedidoRepositorio pedidoRepositorio,
IPagoRepositorio pagoRepositorio, INegocioRepositorio negocioRepositorio, IFacturaRepositorio facturaRepositorio,
IServicioSri servicioSri, IEnviadorCorreo enviadorCorreo, IGeneradorRide generadorRide) {
return new FacturaUseCaseImpl(cuentaRepositorio, pedidoRepositorio, pagoRepositorio, negocioRepositorio,
facturaRepositorio, servicioSri, enviadorCorreo, generadorRide, java.time.Duration.ofSeconds(2));
}

@Bean
RidePdfGenerador generadorRide() {
return new RidePdfGenerador();
}

@Bean
INotaCreditoRepositorio notaCreditoRepositorio(INotaCreditoJpaRepositorio jpaRepository) {
return new NotaCreditoRepositorioImpl(jpaRepository);
}

@Bean
INotaCreditoUseCase notaCreditoUseCase(IFacturaRepositorio facturaRepositorio, INotaCreditoRepositorio notaRepositorio,
INegocioRepositorio negocioRepositorio, IServicioSri servicioSri, IEnviadorCorreo enviadorCorreo,
IGeneradorRideNotaCredito generadorRideNc) {
return new NotaCreditoUseCaseImpl(facturaRepositorio, notaRepositorio, negocioRepositorio, servicioSri, enviadorCorreo,
generadorRideNc, java.time.Duration.ofSeconds(2));
}

@Bean
IEnviadorCorreo enviadorCorreo(IConfiguracionCorreoRepositorio configuracionRepositorio, ICifrador cifrador,
@org.springframework.beans.factory.annotation.Value("${correo.host:}") String host,
@org.springframework.beans.factory.annotation.Value("${correo.puerto:587}") int puerto,
@org.springframework.beans.factory.annotation.Value("${correo.usuario:}") String usuario,
@org.springframework.beans.factory.annotation.Value("${correo.clave:}") String clave,
@org.springframework.beans.factory.annotation.Value("${correo.remitente:}") String remitente) {
return new CorreoConfigurable(configuracionRepositorio, cifrador,
CorreoSmtp.desde(host, puerto, usuario, clave, remitente));
}

@Bean
INegocioRepositorio negocioRepositorio(INegocioJpaRepositorio jpaRepository) {
return new NegocioRepositorioImpl(jpaRepository);
}

@Bean
INegocioUseCase negocioUseCase(INegocioRepositorio repositorio) {
return new NegocioUseCaseImpl(repositorio);
}

@Bean
IPedidoRepositorio pedidoRepositorio(IPedidoJpaRepositorio jpaRepository, IPedidoJpaMapper mapper) {
return new PedidoRepositorioImpl(jpaRepository, mapper);
}

@Bean
IGestionStockServicio gestionStockServicio(IProductoRepositorio productoRepositorio) {
return new GestionStockServicioImpl(productoRepositorio);
}

@Bean
IPedidoUseCase pedidoUseCase(IPedidoRepositorio repositorio, IGestionStockServicio stockServicio,
ICuentaRepositorio cuentaRepositorio,
IMesaRepositorio mesaRepositorio,
PedidoHistorialService historialService) {
return new PedidoUseCaseImpl(repositorio, stockServicio, cuentaRepositorio, mesaRepositorio, historialService);
}

@Bean
IPedidoDetalleRepositorio pedidodetalleRepositorio(IPedidoDetalleJpaRepositorio jpaRepository,
IPedidoDetalleJpaMapper mapper) {
return new PedidoDetalleRepositorioImpl(jpaRepository, mapper);
}

@Bean
IPedidoDetalleUseCase pedidodetalleUseCase(IPedidoDetalleRepositorio repositorio,
IPedidoRepositorio pedidoRepositorio, IProductoRepositorio productoRepositorio,
ICuentaRepositorio cuentaRepositorio, IGestionStockServicio stockServicio) {
return new PedidoDetalleUseCaseImpl(repositorio, pedidoRepositorio, productoRepositorio, cuentaRepositorio,
stockServicio);
}

@Bean
IUsuarioRepositorio usuarioRepositorio(IUsuarioJpaRepositorio jpaRepository, IUsuarioJpaMapper mapper) {
return new UsuarioRepositorioImpl(jpaRepository, mapper);
}

@Bean
IUsuarioUseCase usuarioUseCase(IUsuarioRepositorio repositorio, PasswordEncoder passwordEncoder) {
return new UsuarioUseCaseImpl(repositorio, passwordEncoder);
}

@Bean
ICajaTurnoRepositorio cajaTurnoRepositorio(ICajaTurnoJpaRepositorio jpaRepositorio) {
return new CajaTurnoRepositorioImpl(jpaRepositorio);
}

@Bean
IPagoRepositorio pagoRepositorio(IPagoJpaRepositorio jpaRepositorio) {
return new PagoRepositorioImpl(jpaRepositorio);
}

@Bean
com.lachozag4.pisip.dominio.repositorios.IPagoItemRepositorio pagoItemRepositorio(
com.lachozag4.pisip.infraestructura.repositorios.IPagoItemJpaRepositorio jpaRepositorio) {
return new com.lachozag4.pisip.infraestructura.persistencia.adaptadores.PagoItemRepositorioImpl(jpaRepositorio);
}

@Bean
ICajaUseCase cajaUseCase(ICajaTurnoRepositorio cajaRepositorio, IPagoRepositorio pagoRepositorio) {
return new CajaUseCaseImpl(cajaRepositorio, pagoRepositorio);
}

@Bean
com.lachozag4.pisip.aplicacion.casosuso.entradas.IVentaDirectaUseCase ventaDirectaUseCase(
IPedidoUseCase pedidoUseCase, ICuentaRepositorio cuentaRepositorio, IPedidoRepositorio pedidoRepositorio,
IPagoUseCase pagoUseCase, ICajaTurnoRepositorio cajaRepositorio) {
return new com.lachozag4.pisip.aplicacion.casosuso.impl.VentaDirectaUseCaseImpl(pedidoUseCase, cuentaRepositorio,
pedidoRepositorio, pagoUseCase, cajaRepositorio);
}

@Bean
IPagoUseCase pagoUseCase(IPagoRepositorio pagoRepositorio, ICuentaRepositorio cuentaRepositorio,
ICajaTurnoRepositorio cajaRepositorio, IMesaRepositorio mesaRepositorio,
com.lachozag4.pisip.aplicacion.servicios.ComprobanteService comprobanteService,
IPedidoRepositorio pedidoRepositorio,
PedidoHistorialService historialService,
com.lachozag4.pisip.dominio.repositorios.IPagoItemRepositorio pagoItemRepositorio) {
return new PagoUseCaseImpl(pagoRepositorio, cuentaRepositorio, cajaRepositorio, mesaRepositorio, comprobanteService,
pedidoRepositorio, historialService, pagoItemRepositorio);
}

@Bean
IReporteUseCase reporteUseCase(IPedidoRepositorio pedidoRepositorio, IPagoRepositorio pagoRepositorio) {
return new ReporteUseCaseImpl(pedidoRepositorio, pagoRepositorio);
}

@Bean
CommandLineRunner asegurarCategoriaBar(ICategoriaRepositorio categoriaRepositorio) {
return args -> {
boolean existeBar = categoriaRepositorio.listarTodas().stream()
.anyMatch(c -> c.getNombre() != null && c.getNombre().trim().equalsIgnoreCase("BAR"));
if (!existeBar) {
categoriaRepositorio.guardar(
new Categoria(0, "BAR", "Bebidas y snacks (sin preparación de cocina)", true));
}
};
}
}

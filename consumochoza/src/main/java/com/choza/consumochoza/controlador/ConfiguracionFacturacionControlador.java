package com.choza.consumochoza.controlador;

import java.io.IOException;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.choza.consumochoza.modelo.dto.EstadoCorreoDTO;
import com.choza.consumochoza.modelo.dto.EstadoFirmaDTO;
import com.choza.consumochoza.service.IConfiguracionFacturacionService;

import lombok.RequiredArgsConstructor;

/** Firma electronica y correo de la facturacion: se cargan y configuran aqui, sin tocar el servidor. Solo ADMIN. */
@Controller
@RequestMapping("/configuracion/facturacion")
@RequiredArgsConstructor
public class ConfiguracionFacturacionControlador {

    private final IConfiguracionFacturacionService configuracionService;

    @GetMapping
    public String ver(Model model) {
        EstadoFirmaDTO firma = null;
        EstadoCorreoDTO correo = null;
        try {
            firma = configuracionService.estadoFirma();
        } catch (Exception e) {
            model.addAttribute("mensajeError", e.getMessage());
        }
        try {
            correo = configuracionService.estadoCorreo();
        } catch (Exception e) {
            if (!model.containsAttribute("mensajeError")) model.addAttribute("mensajeError", e.getMessage());
        }
        model.addAttribute("firma", firma != null ? firma : new EstadoFirmaDTO());
        model.addAttribute("correo", correo != null ? correo : new EstadoCorreoDTO());
        return "Configuracion/Facturacion";
    }

    @PostMapping("/firma")
    public String guardarFirma(@RequestParam("archivo") MultipartFile archivo, @RequestParam("clave") String clave,
                               RedirectAttributes redirect) {
        try {
            if (archivo == null || archivo.isEmpty()) {
                redirect.addFlashAttribute("mensajeError", "Elige el archivo .p12 de tu firma electrónica.");
                return "redirect:/configuracion/facturacion";
            }
            EstadoFirmaDTO e = configuracionService.guardarFirma(archivo.getBytes(), archivo.getOriginalFilename(), clave);
            redirect.addFlashAttribute("mensajeOk", "Firma electrónica guardada a nombre de " + e.getTitular()
                    + ", vigente hasta el " + e.getValidoHasta() + ".");
        } catch (IOException e) {
            redirect.addFlashAttribute("mensajeError", "No se pudo leer el archivo elegido.");
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
        }
        return "redirect:/configuracion/facturacion";
    }

    @PostMapping("/firma/eliminar")
    public String eliminarFirma(RedirectAttributes redirect) {
        try {
            configuracionService.eliminarFirma();
            redirect.addFlashAttribute("mensajeOk", "Se quitó la firma electrónica del sistema.");
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
        }
        return "redirect:/configuracion/facturacion";
    }

    @PostMapping("/correo")
    public String guardarCorreo(@RequestParam String host, @RequestParam(defaultValue = "587") int puerto,
                                @RequestParam(required = false) String usuario,
                                @RequestParam(required = false) String clave, @RequestParam String remitente,
                                RedirectAttributes redirect) {
        try {
            configuracionService.guardarCorreo(host, puerto, usuario, clave, remitente);
            redirect.addFlashAttribute("mensajeOk", "Configuración del correo guardada. Envía un correo de prueba para comprobarla.");
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
        }
        return "redirect:/configuracion/facturacion";
    }

    @PostMapping("/correo/eliminar")
    public String eliminarCorreo(RedirectAttributes redirect) {
        try {
            configuracionService.eliminarCorreo();
            redirect.addFlashAttribute("mensajeOk", "Se quitó la configuración del correo del sistema.");
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
        }
        return "redirect:/configuracion/facturacion";
    }

    @PostMapping("/correo/probar")
    public String probarCorreo(@RequestParam String destino, RedirectAttributes redirect) {
        try {
            configuracionService.probarCorreo(destino);
            redirect.addFlashAttribute("mensajeOk", "Correo de prueba enviado a " + destino.trim() + ". Revisa la bandeja de entrada.");
        } catch (Exception e) {
            redirect.addFlashAttribute("mensajeError", e.getMessage());
        }
        return "redirect:/configuracion/facturacion";
    }
}

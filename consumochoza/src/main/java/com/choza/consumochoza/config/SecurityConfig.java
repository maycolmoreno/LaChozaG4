	package com.choza.consumochoza.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import lombok.RequiredArgsConstructor;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

	private final ApiAuthenticationProvider apiAuthenticationProvider;

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
		http.authorizeHttpRequests(auth -> auth
				// Recursos públicos
				.requestMatchers("/login", "/setup-admin", "/css/**", "/js/**", "/assets/**", "/images/**", "/dist/**",
						"/manifest.json", "/sw.js", "/offline.html", "/actuator/health", "/actuator/health/**",
						"/actuator/info", "/menu")
				.permitAll()

				// === RUTAS POR ROL ===

				// API del KDS de cocina
				.requestMatchers("/api/pos/cocina/**").hasAnyRole("COCINA", "ADMIN")

				// Cambio de estado de pedidos desde POS/KDS
				.requestMatchers("/api/pos/pedidos/**").hasAnyRole("CAMARERO", "ADMIN", "CAJERO", "COCINA", "BAR")

				// API de la pantalla de barra
				.requestMatchers("/api/pos/bar/**").hasAnyRole("BAR", "ADMIN")

				// Facturacion electronica: solo ADMIN y CAJERO
				.requestMatchers("/facturas/**", "/api/facturas/**", "/notas-credito/**").hasAnyRole("ADMIN", "CAJERO")

				// Cobro desde el mapa de mesas: solo ADMIN y CAJERO
				.requestMatchers("/api/pos/cuentas/*/resumen", "/api/pos/cuentas/*/items", "/api/pos/cuentas/*/cobrar")
				.hasAnyRole("ADMIN", "CAJERO")

				// API del POS (clientes, cuentas, pedidos activos y soporte general)
				.requestMatchers("/api/pos/**").hasAnyRole("CAMARERO", "ADMIN", "CAJERO")

				// COCINA: ve pedidos pendientes (ADMIN también puede acceder)
				.requestMatchers("/cocina/**").hasAnyRole("COCINA", "ADMIN")

				// BAR: ve los pedidos de bebidas pendientes de preparar
				.requestMatchers("/bar/**").hasAnyRole("BAR", "ADMIN")

				// Cancelación de pedidos (con motivo): ADMIN cualquiera; CAMARERO solo los suyos pendientes (lo valida la API)
				.requestMatchers("/pedidos/eliminar/**").hasAnyRole("ADMIN", "CAMARERO")

				// Creación y cambios operativos de pedidos desde mesas: ADMIN/CAMARERO/CAJERO
				.requestMatchers("/pedidos/nuevo", "/pedidos/guardar", "/pedidos/editar/**",
						"/pedidos/finalizar/**", "/pedidos/entregar/**", "/pedidos/entregar-todo",
						"/pedidos/enviar-cocina/**", "/pedidos/enviar-bar/**", "/pedidos/finalizar-bar/**")
				.hasAnyRole("CAMARERO", "ADMIN", "CAJERO")

				// Consulta de pedidos
				.requestMatchers("/pedidos/**").hasAnyRole("CAMARERO", "ADMIN", "CAJERO")

				// CUENTAS: admin y cajero gestionan cobros
				.requestMatchers("/cuentas/**").hasAnyRole("ADMIN", "CAJERO")

				// CAJA: solo admin y cajero
				.requestMatchers("/caja/**").hasAnyRole("ADMIN", "CAJERO")

				// ADMIN: acceso total a configuración y reportes
				.requestMatchers("/usuario/**", "/categoria/**", "/producto/**", "/mesa/**",
						"/cliente/**", "/comedor/**", "/reportes/**", "/negocio/**", "/configuracion/**")
				.hasRole("ADMIN")

				// Todo lo demás requiere autenticación
				.anyRequest().authenticated())
				.formLogin(form -> form.loginPage("/login").loginProcessingUrl("/login")
						.successHandler(authenticationSuccessHandler()).failureUrl("/login?error=true")
						.usernameParameter("username").passwordParameter("password").permitAll())
				.logout(logout -> logout.logoutUrl("/logout").logoutSuccessUrl("/login?logout=true")
						.invalidateHttpSession(true).deleteCookies("JSESSIONID").permitAll())
				.exceptionHandling(ex -> ex.accessDeniedPage("/acceso-denegado"))
				.sessionManagement(session -> session.maximumSessions(-1)
						.sessionRegistry(sessionRegistry()));

		return http.build();
	}

	@Bean
	AuthenticationSuccessHandler authenticationSuccessHandler() {
		return (request, response, authentication) -> {
			Object principal = authentication.getPrincipal();
			boolean esAdmin = authentication.getAuthorities().stream()
					.anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
			if (esAdmin && principal instanceof CustomUserDetails customUser
					&& customUser.isRequiereCambioPassword()) {
				response.sendRedirect(request.getContextPath() + "/usuario/cambiar-password");
			} else {
				response.sendRedirect(request.getContextPath() + "/");
			}
		};
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager() {
		return new ProviderManager(apiAuthenticationProvider);
	}

	@Bean
	SessionRegistry sessionRegistry() {
		return new SessionRegistryImpl();
	}

	@Bean
	static HttpSessionEventPublisher httpSessionEventPublisher() {
		return new HttpSessionEventPublisher();
	}
}

package co.edu.unal.gym;

import co.edu.unal.gym.aplicacion.*;
import co.edu.unal.gym.dominio.*;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;

public final class ModuloTest {
    private static int pruebas;
    private static final UUID COACH = UUID.randomUUID();
    private static final UUID ALUMNO = UUID.randomUUID();
    private static final UUID OTRO = UUID.randomUUID();
    private static final UUID EJERCICIO = UUID.randomUUID();
    private static final Acceso.Identidad coach = new Acceso.Identidad(COACH, Acceso.Rol.COACH);
    private static final Acceso.Identidad alumno = new Acceso.Identidad(ALUMNO, Acceso.Rol.ALUMNO);
    private static final Acceso.Identidad otro = new Acceso.Identidad(OTRO, Acceso.Rol.ALUMNO);
    private static boolean asignado = true;
    private static final Acceso acceso = new Acceso() {
        public boolean alumnoAsignado(UUID c, UUID a) { return asignado && c.equals(COACH) && a.equals(ALUMNO); }
        public boolean ejercicioDelCoach(UUID c, UUID e) { return c.equals(COACH) && e.equals(EJERCICIO); }
        public boolean ejercicioAsignado(UUID a, UUID e) { return a.equals(ALUMNO) && e.equals(EJERCICIO); }
    };

    public static void main(String[] args) {
        var almacen = new Planes();
        var servicio = new ServicioAlimentacion(almacen, acceso);
        var datos = datos();
        var plan = servicio.crear(coach, ALUMNO, datos);
        prueba("crear y consultar plan propio", () -> igual(plan, servicio.consultar(alumno, plan.id())));
        prueba("identidad ausente", () -> fallo(Fallo.Codigo.NO_AUTENTICADO, () -> servicio.consultar(null, plan.id())));
        prueba("alumno no puede crear", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> servicio.crear(alumno, ALUMNO, datos)));
        prueba("coach sin relación", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> servicio.crear(coach, OTRO, datos)));
        prueba("lectura de otro alumno", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> servicio.consultar(otro, plan.id())));
        prueba("alumno no puede actualizar", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> servicio.actualizar(alumno, plan.id(), 0, datos)));
        prueba("alumno no puede eliminar", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> servicio.eliminar(alumno, plan.id(), 0)));
        prueba("otro coach no puede consultar", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> servicio.consultar(new Acceso.Identidad(OTRO, Acceso.Rol.COACH), plan.id())));
        prueba("actualizar conserva identidad y aumenta versión", () -> {
            var nuevo = servicio.actualizar(coach, plan.id(), 0, datos);
            igual(plan.id(), nuevo.id()); igual(ALUMNO, nuevo.alumnoId()); igual(1L, nuevo.version());
        });
        prueba("actualización obsoleta", () -> fallo(Fallo.Codigo.CONFLICTO, () -> servicio.actualizar(coach, plan.id(), 0, datos)));
        prueba("eliminación obsoleta", () -> fallo(Fallo.Codigo.CONFLICTO, () -> servicio.eliminar(coach, plan.id(), 0)));
        prueba("paginación limitada", () -> invalido(() -> servicio.listar(alumno, ALUMNO, 0, 51)));
        prueba("listado ajeno", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> servicio.listar(otro, ALUMNO, 0, 10)));
        prueba("listado propio", () -> igual(1, servicio.listar(alumno, ALUMNO, 0, 10).size()));
        prueba("revocación de relación", () -> {
            asignado = false;
            try {
                fallo(Fallo.Codigo.PROHIBIDO, () -> servicio.consultar(alumno, plan.id()));
                igual(0, servicio.listar(alumno, ALUMNO, 0, 10).size());
            } finally { asignado = true; }
        });
        prueba("carrera al guardar", () -> {
            almacen.rechazarCambio = true;
            try { fallo(Fallo.Codigo.CONFLICTO, () -> servicio.actualizar(coach, plan.id(), 1, datos)); }
            finally { almacen.rechazarCambio = false; }
            igual(1L, servicio.consultar(coach, plan.id()).version());
        });
        prueba("borrado y recurso inexistente", () -> {
            servicio.eliminar(coach, plan.id(), 1);
            fallo(Fallo.Codigo.NO_ENCONTRADO, () -> servicio.consultar(alumno, plan.id()));
        });
        prueba("cantidad cero", () -> invalido(() -> new PlanAlimentacion.Porcion("Arroz", BigDecimal.ZERO, PlanAlimentacion.Unidad.GRAMOS)));
        prueba("precisión de cantidad", () -> invalido(() -> new PlanAlimentacion.Porcion("Arroz", new BigDecimal("1.001"), PlanAlimentacion.Unidad.GRAMOS)));
        prueba("vigencia invertida", () -> invalido(() -> new PlanAlimentacion.Builder(UUID.randomUUID(), COACH, ALUMNO).nombre("Plan").vigencia(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)).comida(comida()).build()));
        prueba("plan sin comidas", () -> invalido(() -> new PlanAlimentacion.Builder(UUID.randomUUID(), COACH, ALUMNO).nombre("Plan").vigencia(LocalDate.now(), LocalDate.now()).build()));
        prueba("comidas duplicadas", () -> {
            var c = comida();
            invalido(() -> new PlanAlimentacion.Builder(UUID.randomUUID(), COACH, ALUMNO).nombre("Plan").vigencia(LocalDate.now(), LocalDate.now()).comida(c).comida(c).build());
        });
        prueba("colecciones inmutables", () -> {
            var comidas = new ArrayList<>(List.of(comida()));
            var d = new ServicioAlimentacion.Datos("Plan", LocalDate.now(), LocalDate.now(), comidas, "");
            comidas.clear(); igual(1, d.comidas().size());
            try { d.comidas().clear(); throw new AssertionError(); } catch (UnsupportedOperationException esperado) { }
        });
        var contenido = new ServicioContenido(new Contenidos(), acceso);
        var recurso = new ContenidoEjercicio.RecursoMultimedia(ContenidoEjercicio.Tipo.VIDEO, URI.create("https://example.com/ejercicio.mp4"), "Demostración del ejercicio");
        prueba("crear y consultar contenido asignado", () -> {
            var c = contenido.guardar(coach, EJERCICIO, "Sentadilla", "Seguir las instrucciones asignadas", recurso, -1);
            igual(0L, c.version()); igual(c, contenido.consultar(alumno, EJERCICIO));
        });
        prueba("alumno no edita contenido", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> contenido.guardar(alumno, EJERCICIO, "Nombre", "Instrucción", recurso, 0)));
        prueba("ejercicio ajeno", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> contenido.guardar(coach, UUID.randomUUID(), "Nombre", "Instrucción", recurso, -1)));
        prueba("contenido no asignado", () -> fallo(Fallo.Codigo.PROHIBIDO, () -> contenido.consultar(otro, EJERCICIO)));
        prueba("contenido obsoleto", () -> fallo(Fallo.Codigo.CONFLICTO, () -> contenido.guardar(coach, EJERCICIO, "Nombre", "Instrucción", recurso, -1)));
        prueba("actualizar contenido", () -> igual(1L, contenido.guardar(coach, EJERCICIO, "Nombre", "Instrucción", recurso, 0).version()));
        prueba("URL insegura", () -> invalido(() -> new ContenidoEjercicio.RecursoMultimedia(ContenidoEjercicio.Tipo.IMAGEN, URI.create("javascript:alert(1)"), "Imagen")));
        prueba("URL con credenciales", () -> invalido(() -> new ContenidoEjercicio.RecursoMultimedia(ContenidoEjercicio.Tipo.IMAGEN, URI.create("https://usuario:clave@example.com/foto"), "Imagen")));
        prueba("URL relativa", () -> invalido(() -> new ContenidoEjercicio.RecursoMultimedia(ContenidoEjercicio.Tipo.IMAGEN, URI.create("/foto.png"), "Imagen")));
        System.out.println(pruebas + " pruebas aprobadas");
    }

    private static PlanAlimentacion.Comida comida() {
        return new PlanAlimentacion.Comida(UUID.randomUUID(), "Desayuno", LocalTime.of(7, 0), List.of(new PlanAlimentacion.Porcion("Avena", new BigDecimal("40"), PlanAlimentacion.Unidad.GRAMOS)));
    }
    private static ServicioAlimentacion.Datos datos() {
        return new ServicioAlimentacion.Datos("Plan semanal", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7), List.of(comida()), "");
    }
    private static void prueba(String nombre, Runnable cuerpo) {
        try { cuerpo.run(); pruebas++; }
        catch (Throwable error) { throw new AssertionError(nombre, error); }
    }
    private static void igual(Object esperado, Object actual) {
        if (!Objects.equals(esperado, actual)) throw new AssertionError(esperado + " != " + actual);
    }
    private static void fallo(Fallo.Codigo codigo, Runnable cuerpo) {
        try { cuerpo.run(); throw new AssertionError("Falta rechazo " + codigo); }
        catch (Fallo error) { igual(codigo, error.codigo()); }
    }
    private static void invalido(Runnable cuerpo) {
        try { cuerpo.run(); throw new AssertionError("Falta validación"); }
        catch (IllegalArgumentException esperado) { }
    }
    private static final class Planes implements ServicioAlimentacion.Repositorio {
        final Map<UUID, PlanAlimentacion> valores = new HashMap<>();
        boolean rechazarCambio;
        public Optional<PlanAlimentacion> buscar(UUID id) { return Optional.ofNullable(valores.get(id)); }
        public List<PlanAlimentacion> listar(UUID alumno, int offset, int limite) {
            return valores.values().stream().filter(p -> p.alumnoId().equals(alumno)).sorted(Comparator.comparing(PlanAlimentacion::id)).skip(offset).limit(limite).toList();
        }
        public boolean insertar(PlanAlimentacion p) { return valores.putIfAbsent(p.id(), p) == null; }
        public boolean reemplazar(PlanAlimentacion p, long version) {
            var actual = valores.get(p.id());
            if (rechazarCambio || actual == null || actual.version() != version) return false;
            return valores.replace(p.id(), actual, p);
        }
        public boolean eliminar(UUID id, long version) {
            var actual = valores.get(id);
            return actual != null && actual.version() == version && valores.remove(id, actual);
        }
    }
    private static final class Contenidos implements ServicioContenido.Repositorio {
        final Map<UUID, ContenidoEjercicio> valores = new HashMap<>();
        public Optional<ContenidoEjercicio> buscar(UUID id) { return Optional.ofNullable(valores.get(id)); }
        public boolean guardar(ContenidoEjercicio c, long version) {
            var actual = valores.get(c.ejercicioId());
            if (actual == null) return version == -1 && valores.putIfAbsent(c.ejercicioId(), c) == null;
            return actual.version() == version && valores.replace(c.ejercicioId(), actual, c);
        }
    }
}


package libreria.models;

import java.util.Date;

/**
 * Modelo Administrador - Libreria Brenda
 * Coincide con la tabla "administradores". Antes esta tabla existia en la
 * BD pero el login de admin usaba credenciales fijas en el codigo; ahora
 * LoginServlet valida contra esta tabla de verdad (ver AdministradorDAO).
 */
public class Administrador {

    private int     id;
    private Integer tenantId;
    private String  rol = "ADMIN"; // SUPERADMIN, ADMIN, VENDEDOR
    private String  nombre;
    private String  email;
    private String  codigoEmpleado;
    private Date    fechaRegistro;
    private boolean activo = true;

    // ---- Getters ----
    public int     getId()             { return id; }
    public Integer getTenantId()       { return tenantId; }
    public String  getRol()            { return rol; }
    public String  getNombre()         { return nombre; }
    public String  getEmail()          { return email; }
    public String  getCodigoEmpleado() { return codigoEmpleado; }
    public Date    getFechaRegistro()  { return fechaRegistro; }
    public boolean isActivo()          { return activo; }

    public boolean esSuperAdmin() { return "SUPERADMIN".equalsIgnoreCase(rol); }
    public boolean esAdmin()      { return "ADMIN".equalsIgnoreCase(rol); }
    public boolean esVendedor()   { return "VENDEDOR".equalsIgnoreCase(rol); }

    // ---- Setters ----
    public void setId(int id)                           { this.id = id; }
    public void setTenantId(Integer tenantId)           { this.tenantId = tenantId; }
    public void setRol(String rol)                      { this.rol = rol; }
    public void setNombre(String nombre)                 { this.nombre = nombre; }
    public void setEmail(String email)                   { this.email = email; }
    public void setCodigoEmpleado(String codigoEmpleado) { this.codigoEmpleado = codigoEmpleado; }
    public void setFechaRegistro(Date fechaRegistro)     { this.fechaRegistro = fechaRegistro; }
    public void setActivo(boolean activo)                { this.activo = activo; }

    @Override
    public String toString() {
        return "Administrador{id=" + id + ", tenantId=" + tenantId + ", rol=" + rol + ", nombre=" + nombre + ", email=" + email + "}";
    }
}

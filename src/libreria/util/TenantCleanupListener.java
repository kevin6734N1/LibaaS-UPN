package libreria.util;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebListener;
import java.util.concurrent.*;

@WebListener
public final class TenantCleanupListener implements ServletContextListener {
    private ScheduledExecutorService worker;
    public void contextInitialized(ServletContextEvent event) {
        worker=Executors.newSingleThreadScheduledExecutor(r->{Thread t=new Thread(r,"libaas-cierre-tiendas");t.setDaemon(true);return t;});
        worker.scheduleWithFixedDelay(()->{
            try {int count=new TenantCleanup().run();if(count>0) event.getServletContext().log("Tiendas con cierre vencido eliminadas: "+count);}
            catch(Exception e) {event.getServletContext().log("No se completó la revisión de cierres; se reintentará",e);}
        },5,60,TimeUnit.SECONDS);
    }
    @Override
    public void contextDestroyed(ServletContextEvent event) {
        try {
            if (worker != null) {
            worker.shutdownNow();
            }
        } finally {
            // Corta las sondas de validación antes de cerrar el pool:
            // una tarea tardía lo re-crearía tras el undeploy.
            ConexionBD.marcarApagado();
            ConexionBD.cerrarPool();
        }
    }
}

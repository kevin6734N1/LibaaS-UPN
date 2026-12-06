package libreria.util;

import jakarta.servlet.ServletContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpSession;
import java.util.Collections;
import java.util.Enumeration;
import java.util.ArrayList;

/** A browser keeps one cookie, but each shop has its own authentication state. */
public final class TenantRequest extends HttpServletRequestWrapper {
    private final int tenantId;
    public TenantRequest(HttpServletRequest request, int tenantId) {
        super(request);
        this.tenantId = tenantId;
    }
    @Override public HttpSession getSession(boolean create) {
        HttpSession session = super.getSession(create);
        return session == null ? null : new ScopedSession(session, tenantId);
    }
    @Override public HttpSession getSession() { return getSession(true); }
    public static HttpSession globalSession(HttpSession session) {
        return session instanceof ScopedSession ? ((ScopedSession) session).delegate : session;
    }
    private static final class ScopedSession implements HttpSession {
        private final HttpSession delegate;
        private final String prefix;
        ScopedSession(HttpSession session, int tenantId) {
            delegate = globalSession(session);
            prefix = "shop:" + tenantId + ":";
        }
        public long getCreationTime() { return delegate.getCreationTime(); }
        public String getId() { return delegate.getId(); }
        public long getLastAccessedTime() { return delegate.getLastAccessedTime(); }
        public ServletContext getServletContext() { return delegate.getServletContext(); }
        public void setMaxInactiveInterval(int interval) { delegate.setMaxInactiveInterval(interval); }
        public int getMaxInactiveInterval() { return delegate.getMaxInactiveInterval(); }
        public Object getAttribute(String name) {
            Object value = delegate.getAttribute(prefix + name);
            if (value == null && delegate.getAttribute(prefix + "rol") == null
                    && "SUPERADMIN".equals(delegate.getAttribute("rol"))
                    && java.util.Set.of("rol", "adminId", "adminNombre", "usuario").contains(name)) {
                return delegate.getAttribute(name);
            }
            return value;
        }
        public Enumeration<String> getAttributeNames() {
            ArrayList<String> names = new ArrayList<>();
            Enumeration<String> all = delegate.getAttributeNames();
            while (all.hasMoreElements()) {
                String name = all.nextElement();
                if (name.startsWith(prefix)) names.add(name.substring(prefix.length()));
            }
            return Collections.enumeration(names);
        }
        public void setAttribute(String name, Object value) { delegate.setAttribute(prefix + name, value); }
        public void removeAttribute(String name) { delegate.removeAttribute(prefix + name); }
        public void invalidate() {
            for (String name : Collections.list(getAttributeNames())) removeAttribute(name);
        }
        public boolean isNew() { return delegate.isNew(); }
    }
}

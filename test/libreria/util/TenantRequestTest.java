package libreria.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;

class TenantRequestTest {
    @Test
    void dosTiendasCompartenCookiePeroNoIdentidadNiLogout() {
        var attributes = new ConcurrentHashMap<String, Object>();
        HttpSession browser = mock(HttpSession.class);
        when(browser.getAttribute(anyString())).thenAnswer(i -> attributes.get(i.getArgument(0)));
        when(browser.getAttributeNames()).thenAnswer(i -> Collections.enumeration(attributes.keySet()));
        doAnswer(i -> { attributes.put(i.getArgument(0), i.getArgument(1)); return null; })
                .when(browser).setAttribute(anyString(), any());
        doAnswer(i -> { attributes.remove(i.getArgument(0)); return null; })
                .when(browser).removeAttribute(anyString());
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getSession(anyBoolean())).thenReturn(browser);
        HttpSession brenda = new TenantRequest(request, 1).getSession();
        HttpSession manuel = new TenantRequest(request, 2).getSession();
        brenda.setAttribute("rol", "cliente");
        brenda.setAttribute("clienteId", 11);
        manuel.setAttribute("rol", "ADMIN");
        manuel.setAttribute("adminId", 22);
        assertThat(brenda.getAttribute("clienteId")).isEqualTo(11);
        assertThat(manuel.getAttribute("clienteId")).isNull();
        assertThat(brenda.getAttribute("rol")).isEqualTo("cliente");
        brenda.invalidate();
        assertThat(manuel.getAttribute("adminId")).isEqualTo(22);
        verify(browser, never()).invalidate();
    }
}

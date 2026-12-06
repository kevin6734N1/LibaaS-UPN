function escapeCartHtml(value) {
  return String(value || '').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;').replace(/'/g,'&#39;');
}
// =============================
//  CARRITO - Librería Brenda
// =============================

window.carritoStorageKey = 'libaas:cart:' + (location.pathname.split('/').filter(Boolean)[1] || 'global');
let carrito = JSON.parse(localStorage.getItem(window.carritoStorageKey) || '[]');

function guardar() {
  localStorage.setItem(window.carritoStorageKey, JSON.stringify(carrito));
  localStorage.removeItem(window.carritoStorageKey + ':solicitud');
}

function agregarCarrito(id, nombre, precio) {
  const item = carrito.find(i => i.id === id);
  if (item) {
    item.qty++;
  } else {
    carrito.push({ id, nombre, precio, qty: 1, icon: 'images/producto-generico.png' });
  }
  guardar();
  actualizarBadge();
  mostrarToast(nombre);
}

function actualizarBadge() {
  const total = carrito.reduce((s, i) => s + i.qty, 0);
  const b = document.getElementById('carrito-badge');
  if (b) b.textContent = total;
}

function mostrarToast(nombre) {
  let t = document.getElementById('toast-carrito');
  if (!t) {
    t = document.createElement('div');
    t.id = 'toast-carrito';
    t.style.cssText = `
      position:fixed; bottom:24px; right:24px; background:#1259C3;
      color:white; padding:14px 22px; border-radius:10px;
      font-weight:700; font-size:0.9rem; z-index:9999;
      box-shadow:0 4px 16px rgba(0,0,0,0.25); transition:opacity 0.3s;
    `;
    document.body.appendChild(t);
  }
  t.innerHTML = `<img src="images/check.png" alt="" style="width:16px;height:16px;vertical-align:middle;margin-right:6px;">"${escapeCartHtml(nombre)}" añadido al carrito`;
  t.style.opacity = '1';
  clearTimeout(window._toastTimer);
  window._toastTimer = setTimeout(() => { t.style.opacity = '0'; }, 2500);
}

function cambiarQty(idx, delta) {
  carrito[idx].qty += delta;
  if (carrito[idx].qty <= 0) carrito.splice(idx, 1);
  guardar();
  renderCarrito();
}

function eliminarItem(idx) {
  carrito.splice(idx, 1);
  guardar();
  renderCarrito();
}

// === Estado de Modalidad de Entrega y Cupones (Semana 3A) ===
let modalidadEntrega = 'delivery'; // 'delivery' | 'recojo'
let cuponAplicado = null; // { codigo, tipo, valor, descuento }

// === Cálculo de Totales LibaaS (Semana 3A) ===
// Subtotal de productos. Envío: S/ 10 si subtotal < S/ 40; gratis (S/ 0) desde S/ 40 inclusive.
// Recojo en local es siempre gratis (S/ 0).
// El umbral de S/ 40 se evalúa sobre el subtotal de productos ANTES del cupón.
function calcularTotales() {
  const subtotal = carrito.reduce((s, i) => s + i.precio * i.qty, 0);
  const esRecojo = (modalidadEntrega === 'recojo');
  const envio = (esRecojo || subtotal >= 40) ? 0 : 10;

  let descuento = 0;
  if (cuponAplicado && subtotal > 0) {
    if (cuponAplicado.tipo === 'PORCENTAJE') {
      descuento = subtotal * (cuponAplicado.valor / 100.0);
    } else {
      descuento = cuponAplicado.valor;
    }
    descuento = Math.min(descuento, subtotal);
    descuento = Math.round(descuento * 100) / 100;
  }

  const subtotalConDescuento = Math.max(0, Math.round((subtotal - descuento) * 100) / 100);
  const total = Math.round((subtotalConDescuento + envio) * 100) / 100;

  return { subtotal, descuento, envio, total, esRecojo };
}

function cambiarModalidadEntrega(tipo) {
  modalidadEntrega = tipo;
  const contDir = document.getElementById('contenedor-direccion');
  const avisoRecojo = document.getElementById('aviso-recojo');
  if (tipo === 'recojo') {
    if (contDir) contDir.style.display = 'none';
    if (avisoRecojo) avisoRecojo.style.display = 'block';
  } else {
    if (contDir) contDir.style.display = 'block';
    if (avisoRecojo) avisoRecojo.style.display = 'none';
  }
  renderCarrito();
}

function aplicarCupon() {
  const inputCupon = document.getElementById('input-cupon');
  const btnAplicar = document.getElementById('btn-aplicar-cupon');
  const btnQuitar = document.getElementById('btn-quitar-cupon');
  if (!inputCupon) return;

  const codigo = inputCupon.value.trim().toUpperCase();
  if (!codigo) {
    mostrarMensajeCupon('Por favor ingresa un código de cupón.', false);
    return;
  }

  const { subtotal } = calcularTotales();
  if (subtotal <= 0) {
    mostrarMensajeCupon('Agrega productos al carrito primero.', false);
    return;
  }

  if (btnAplicar) {
    btnAplicar.disabled = true;
    btnAplicar.textContent = '...';
  }

  fetch('CuponServlet?accion=validar&codigo=' + encodeURIComponent(codigo) + '&subtotal=' + subtotal)
    .then(r => r.json())
    .then(data => {
      if (btnAplicar) {
        btnAplicar.disabled = false;
        btnAplicar.textContent = 'Aplicar';
      }
      if (data.ok) {
        cuponAplicado = {
          codigo: data.codigo,
          tipo: data.tipo,
          valor: data.valor,
          descuento: data.descuento
        };
        inputCupon.disabled = true;
        if (btnAplicar) btnAplicar.style.display = 'none';
        if (btnQuitar) btnQuitar.style.display = 'inline-block';
        const txtDesc = data.tipo === 'PORCENTAJE' ? (data.valor + '% de descuento') : ('S/ ' + data.valor.toFixed(2) + ' de descuento');
        mostrarMensajeCupon('¡Cupón aplicado con éxito! (' + txtDesc + ')', true);
        renderCarrito();
      } else {
        mostrarMensajeCupon(data.error || 'Cupón inválido', false);
      }
    })
    .catch(err => {
      if (btnAplicar) {
        btnAplicar.disabled = false;
        btnAplicar.textContent = 'Aplicar';
      }
      mostrarMensajeCupon('Error de conexión al validar cupón.', false);
    });
}

function quitarCupon() {
  cuponAplicado = null;
  const inputCupon = document.getElementById('input-cupon');
  const btnAplicar = document.getElementById('btn-aplicar-cupon');
  const btnQuitar = document.getElementById('btn-quitar-cupon');
  const msgBox = document.getElementById('cupon-mensaje');

  if (inputCupon) {
    inputCupon.disabled = false;
    inputCupon.value = '';
  }
  if (btnAplicar) {
    btnAplicar.style.display = 'inline-block';
    btnAplicar.disabled = false;
  }
  if (btnQuitar) btnQuitar.style.display = 'none';
  if (msgBox) {
    msgBox.style.display = 'none';
    msgBox.textContent = '';
  }
  renderCarrito();
}

function mostrarMensajeCupon(texto, exito) {
  const msgBox = document.getElementById('cupon-mensaje');
  if (!msgBox) return;
  msgBox.style.display = 'block';
  msgBox.style.color = exito ? '#008744' : '#dc3545';
  msgBox.textContent = texto;
}

function renderCarrito() {
  const lista = document.getElementById('carrito-lista');
  const resumenItems = document.getElementById('resumen-items');
  const resumenTotal = document.getElementById('resumen-total');
  const resumenEnvio = document.getElementById('resumen-envio');
  const filaDescuento = document.getElementById('fila-descuento-cupon');
  const cuponCodigoSpan = document.getElementById('resumen-cupon-codigo');
  const cuponMontoSpan = document.getElementById('resumen-cupon-monto');

  if (!lista) return;

  if (carrito.length === 0) {
    lista.innerHTML = `
      <div style="text-align:center; padding:60px 20px; color:#666">
        <img src="images/empty.png" alt="" style="width:80px;height:80px;margin-bottom:16px;opacity:0.75">
        <h3 style="font-family:Nunito,sans-serif; font-size:1.2rem; margin-bottom:8px">Tu carrito está vacío</h3>
        <p style="font-size:0.9rem; margin-bottom:20px">¡Agrega productos desde nuestra tienda!</p>
        <a href="index.jsp" style="background:#1259C3;color:white;padding:12px 28px;border-radius:8px;font-weight:700;text-decoration:none">Ver productos</a>
      </div>`;
    if (resumenItems) resumenItems.textContent = 'S/ 0.00';
    if (resumenTotal) resumenTotal.textContent = 'S/ 0.00';
    if (resumenEnvio) resumenEnvio.textContent = '¡Gratis!';
    if (filaDescuento) filaDescuento.style.display = 'none';
    return;
  }

  let html = '';

  carrito.forEach((it, idx) => {
    const sub = it.precio * it.qty;
    html += `
      <div class="carrito-item">
        <div class="thumb"><img src="${escapeCartHtml(it.icon || 'images/producto-generico.png')}" alt="${escapeCartHtml(it.nombre)}" style="width:48px;height:48px;object-fit:contain;"></div>
        <div class="det">
          <h4>${escapeCartHtml(it.nombre)}</h4>
          <p class="precio-item">S/ ${it.precio.toFixed(2)} c/u</p>
          <div class="qty-ctrl">
            <button class="qty-btn" onclick="cambiarQty(${idx},-1)">−</button>
            <span class="qty-num">${it.qty}</span>
            <button class="qty-btn" onclick="cambiarQty(${idx},1)">+</button>
          </div>
        </div>
        <div style="text-align:right">
          <div style="font-family:Nunito,sans-serif;font-weight:900;font-size:1.05rem;">S/ ${sub.toFixed(2)}</div>
          <button class="btn-eliminar" onclick="eliminarItem(${idx})"><img src="images/eliminar.png" alt="" style="width:14px;height:14px;vertical-align:middle;margin-right:4px;"> Eliminar</button>
        </div>
      </div>`;
  });

  lista.innerHTML = html;

  const { subtotal, descuento, envio, total, esRecojo } = calcularTotales();

  if (resumenItems) resumenItems.textContent = 'S/ ' + subtotal.toFixed(2);

  if (filaDescuento && cuponCodigoSpan && cuponMontoSpan) {
    if (descuento > 0 && cuponAplicado) {
      filaDescuento.style.display = 'flex';
      cuponCodigoSpan.textContent = cuponAplicado.codigo;
      cuponMontoSpan.textContent = '-S/ ' + descuento.toFixed(2);
    } else {
      filaDescuento.style.display = 'none';
    }
  }

  if (resumenEnvio) {
    if (esRecojo) {
      resumenEnvio.textContent = '¡Gratis! (Recojo)';
      resumenEnvio.style.color = '#00A650';
    } else if (envio === 0) {
      resumenEnvio.textContent = '¡Gratis!';
      resumenEnvio.style.color = '#00A650';
    } else {
      resumenEnvio.textContent = 'S/ ' + envio.toFixed(2);
      resumenEnvio.style.color = '#333';
    }
  }

  if (resumenTotal) resumenTotal.textContent = 'S/ ' + total.toFixed(2);

  actualizarBadge();
}

// Inicializar badge al cargar
document.addEventListener('DOMContentLoaded', () => {
  const checked=document.querySelector('input[name="radioModalidad"]:checked');
  if(checked) modalidadEntrega=checked.value;
  actualizarBadge();
  renderCarrito();
});

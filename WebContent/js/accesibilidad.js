/** Adaptación de colores compartida por todas las páginas de LibaaS. */
(function() {
  'use strict';
  const MODOS = ['ninguno', 'protanopia', 'deuteranopia', 'tritanopia'];
  const CLAVE = 'libaas_modo_daltonismo';
  const scriptUrl = document.currentScript && document.currentScript.src;
  let cambios = 0;
  let guardadoPendiente = Promise.resolve();

  function leerLocal() {
    try { return localStorage.getItem(CLAVE); } catch (_) { return null; }
  }
  function guardarLocal(modo) {
    try { localStorage.setItem(CLAVE, modo); } catch (_) { /* Modo válido durante esta visita. */ }
  }
  function apiUrl() {
    const meta = document.querySelector('meta[name="libaas-accesibilidad-api"]');
    return meta ? meta.content : new URL('../api/accesibilidad', scriptUrl).href;
  }
  function aplicarModo(modo) {
    if (!MODOS.includes(modo)) return;
    MODOS.filter(m => m !== 'ninguno').forEach(m => document.body.classList.remove('modo-' + m));
    if (modo !== 'ninguno') document.body.classList.add('modo-' + modo);
    const select = document.getElementById('select-daltonismo');
    if (select) select.value = modo;
  }
  function cargarPreferencia() {
    const local = leerLocal();
    if (MODOS.includes(local)) aplicarModo(local);
    const version = cambios;
    fetch(apiUrl())
      .then(r => r.ok ? r.json() : null)
      .then(data => {
        if (version !== cambios || !data || !data.ok || !MODOS.includes(data.modo)) return;
        // El valor por defecto del servidor no borra una elección local existente.
        if (data.origen === 'defecto' && MODOS.includes(local)) return;
        aplicarModo(data.modo);
        guardarLocal(data.modo);
      }).catch(() => {});
  }
  function cambiarModo(modo) {
    if (!MODOS.includes(modo)) return;
    cambios++;
    aplicarModo(modo);
    guardarLocal(modo);
    // Conservar el orden de cambios rápidos y terminar el guardado al navegar.
    guardadoPendiente = guardadoPendiente.catch(() => {}).then(() => fetch(apiUrl(), {
      method: 'POST',
      headers: {'Content-Type': 'application/x-www-form-urlencoded'},
      body: new URLSearchParams({modo}).toString(),
      keepalive: true
    })).catch(() => {});
  }
  function agregarSelectorSiFalta() {
    if (document.getElementById('select-daltonismo')) return;
    const barra = document.createElement('div');
    barra.className = 'accesibilidad-bar accesibilidad-flotante';
    const label = document.createElement('label');
    label.htmlFor = 'select-daltonismo';
    label.textContent = 'Adaptación de colores:';
    const select = document.createElement('select');
    select.id = 'select-daltonismo';
    MODOS.forEach(modo => {
      const option = document.createElement('option');
      option.value = modo;
      option.textContent = modo === 'ninguno' ? 'Normal' : modo[0].toUpperCase() + modo.slice(1);
      select.appendChild(option);
    });
    barra.append(label, select);
    document.body.appendChild(barra);
  }
  function iniciar() {
    agregarSelectorSiFalta();
    document.getElementById('select-daltonismo').addEventListener('change', e => cambiarModo(e.target.value));
    cargarPreferencia();
  }
  window.LibaaSAccesibilidad = {cambiarModo, aplicarModo};
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', iniciar);
  else iniciar();
})();
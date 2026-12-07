/*
 * Pantalla de acceso:
 *  - Mostrar u ocultar la contraseña.
 *  - Avisar si Bloq Mayús está activado.
 *  - Recordar el usuario (solo el nombre de usuario, nunca la contraseña) en este equipo.
 *  - Cuentas de demostración: un clic llena usuario y contraseña de laboratorio.
 *  - Al enviar: mostrar el indicador de carga y evitar un segundo envío.
 */
(function () {
  'use strict';
  // Quien prefiere menos movimiento no ve las cajas viajando por la ruta del panel de marca.
  if (window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    Array.prototype.forEach.call(document.querySelectorAll('.marca-ruta'), function (ruta) {
      if (ruta.pauseAnimations) { ruta.pauseAnimations(); }
    });
  }

  var formulario = document.getElementById('formLogin');
  if (!formulario) { return; }

  var usuario = document.getElementById('username');
  var clave = document.getElementById('password');
  var recordar = document.getElementById('recordar');
  var verClave = document.getElementById('verClave');
  var avisoMayus = document.getElementById('avisoMayus');
  var boton = document.getElementById('botonEntrar');
  var CLAVE_ALMACEN = 'logistica.ultimoUsuario';

  // Recordar usuario
  try {
    var guardado = localStorage.getItem(CLAVE_ALMACEN);
    if (guardado && !usuario.value) { usuario.value = guardado; recordar.checked = true; }
  } catch (e) { /* almacenamiento bloqueado: se ignora */ }

  // Enfocar el campo que falta
  (usuario.value ? clave : usuario).focus();

  // Mostrar / ocultar contraseña
  verClave.addEventListener('click', function () {
    var visible = clave.type === 'text';
    clave.type = visible ? 'password' : 'text';
    verClave.textContent = visible ? 'Mostrar' : 'Ocultar';
    verClave.setAttribute('aria-pressed', String(!visible));
    clave.focus();
  });

  // Bloq Mayús
  function revisarMayus(evento) {
    if (evento.getModifierState) { avisoMayus.hidden = !evento.getModifierState('CapsLock'); }
  }
  clave.addEventListener('keyup', revisarMayus);
  clave.addEventListener('keydown', revisarMayus);
  clave.addEventListener('blur', function () { avisoMayus.hidden = true; });

  // Cuentas de demostración
  Array.prototype.forEach.call(document.querySelectorAll('[data-demo]'), function (chip) {
    chip.addEventListener('click', function () {
      usuario.value = chip.getAttribute('data-demo');
      clave.value = 'Demo2026*';
      clave.focus();
    });
  });

  // Envío
  formulario.addEventListener('submit', function (evento) {
    if (!usuario.value.trim() || !clave.value) {
      evento.preventDefault();
      (usuario.value.trim() ? clave : usuario).focus();
      return;
    }
    try {
      if (recordar.checked) { localStorage.setItem(CLAVE_ALMACEN, usuario.value.trim()); }
      else { localStorage.removeItem(CLAVE_ALMACEN); }
    } catch (e) { /* se ignora */ }
    boton.setAttribute('aria-busy', 'true');
    boton.querySelector('.texto').textContent = 'Verificando…';
    boton.querySelector('.girar').hidden = false;
  });

  // Si vuelve con el botón "atrás", el formulario no debe quedar bloqueado.
  window.addEventListener('pageshow', function () {
    boton.removeAttribute('aria-busy');
    boton.querySelector('.texto').textContent = 'Entrar';
    boton.querySelector('.girar').hidden = true;
  });
})();

/*
 * Comportamientos comunes a todas las páginas internas:
 *  1. Confirmación antes de acciones delicadas: un botón o formulario con data-confirmar="¿Seguro...?"
 *     abre un cuadro de diálogo (en lugar del confirm() del navegador). data-confirmar-titulo y
 *     data-confirmar-boton personalizan el título y el texto del botón; data-confirmar-tono="exito" lo pone
 *     verde (una acción positiva, como registrar una entrega) o "primario" lo pone del color principal (por
 *     defecto es rojo). Si el formulario tiene un campo con data-motivo, el cuadro pide un texto y lo copia a
 *     ese campo antes de enviar: el valor de data-motivo es la etiqueta ("Motivo de la devolución") y el
 *     atributo data-motivo-opcional deja escribirlo o no (por defecto es obligatorio).
 *  2. Los mensajes de éxito se cierran solos a los 6 segundos, con una transición suave.
 *  3. Al enviar un formulario se desactiva el botón para evitar doble envío (doble clic = dos registros).
 *  4. Marca en la barra lateral la página actual.
 *  5. Menú lateral desplegable en pantallas pequeñas.
 *  6. Menús flotantes del encabezado (estado de los servicios y usuario).
 *  7. Estado de los servicios en vivo: consulta /portal/estado cada 15 segundos.
 *  8. Cifras que "cuentan" hasta su valor: <span data-contar="1234">.
 *  9. Filtro rápido de tablas pequeñas: <input data-filtrar="idDeLaTabla">.
 * 10. Filtros que se aplican solos: un <select> o casilla con data-autoenviar envía su formulario al cambiar.
 * (Las transiciones entre páginas se atienden en js/transicion.js, que se carga en el <head> para llegar a tiempo.)
 */
(function () {
  'use strict';

  var sinMovimiento = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  // ---------- 1. Confirmación con diálogo ----------
  /**
   * @param motivo null si no se pide texto; si se pide, { etiqueta, opcional }
   * @param tono   'exito' (verde), 'primario' (color principal) o cualquier otro valor (rojo, para acciones delicadas)
   */
  function crearDialogo(texto, titulo, textoBoton, motivo, tono) {
    var dialogo = document.createElement('dialog');
    dialogo.className = 'confirmar';
    dialogo.innerHTML =
      '<form method="dialog">' +
      '  <div class="cuerpo">' +
      '    <h3></h3><p class="texto"></p>' +
      (motivo ? '    <label for="motivoDialogo"></label><textarea id="motivoDialogo" rows="2" maxlength="255"></textarea>' : '') +
      '  </div>' +
      '  <div class="acciones">' +
      '    <button class="boton secundario" value="cancelar" formnovalidate>Cancelar</button>' +
      '    <button class="boton aceptar" value="aceptar"></button>' +
      '  </div>' +
      '</form>';
    dialogo.querySelector('h3').textContent = titulo || 'Confirmar';
    dialogo.querySelector('.texto').textContent = texto;
    var aceptar = dialogo.querySelector('.aceptar');
    aceptar.textContent = textoBoton || 'Aceptar';
    if (tono === 'exito') { aceptar.classList.add('exito'); }
    else if (tono !== 'primario') { aceptar.classList.add('peligro'); }
    if (motivo) {
      dialogo.querySelector('label').textContent = motivo.etiqueta || 'Motivo';
      dialogo.querySelector('textarea').required = !motivo.opcional;
    }
    document.body.appendChild(dialogo);
    return dialogo;
  }

  document.addEventListener('click', function (evento) {
    var disparador = evento.target.closest('[data-confirmar]');
    if (!disparador || disparador.dataset.confirmado === 'si') { return; }
    var formulario = disparador.form || disparador.closest('form');
    if (!formulario) { return; }
    evento.preventDefault();

    var campoMotivo = formulario.querySelector('[data-motivo]');
    var motivo = campoMotivo ? { etiqueta: campoMotivo.dataset.motivo, opcional: campoMotivo.hasAttribute('data-motivo-opcional') } : null;
    var dialogo = crearDialogo(disparador.dataset.confirmar, disparador.dataset.confirmarTitulo,
                               disparador.dataset.confirmarBoton, motivo, disparador.dataset.confirmarTono);
    dialogo.addEventListener('close', function () {
      var acepto = dialogo.returnValue === 'aceptar';
      if (acepto && campoMotivo) {
        campoMotivo.value = dialogo.querySelector('#motivoDialogo').value.trim();
      }
      dialogo.remove();
      if (acepto) {
        disparador.dataset.confirmado = 'si';
        if (formulario.requestSubmit) { formulario.requestSubmit(disparador.type === 'submit' ? disparador : undefined); }
        else { formulario.submit(); }
      }
    });
    dialogo.showModal();
  });

  // ---------- 2. Mensajes que se cierran solos ----------
  Array.prototype.forEach.call(document.querySelectorAll('.mensaje.ok'), function (mensaje) {
    setTimeout(function () {
      mensaje.classList.add('saliendo');
      setTimeout(function () { mensaje.remove(); }, 450);
    }, 6000);
  });

  // ---------- 3. Evitar el doble envío ----------
  document.addEventListener('submit', function (evento) {
    var formulario = evento.target;
    // Los formularios que descargan un archivo (data-descarga) no cambian de página: su botón no debe quedar bloqueado.
    if (!(formulario instanceof HTMLFormElement) || evento.defaultPrevented || formulario.hasAttribute('data-descarga')) { return; }
    var botones = formulario.querySelectorAll('button[type="submit"], button:not([type])');
    Array.prototype.forEach.call(botones, function (boton) {
      boton.setAttribute('aria-busy', 'true');
    });
  });
  // Si el usuario vuelve atrás con el navegador, los botones deben quedar activos.
  window.addEventListener('pageshow', function () {
    Array.prototype.forEach.call(document.querySelectorAll('[aria-busy="true"]'), function (boton) {
      boton.removeAttribute('aria-busy');
    });
  });

  // ---------- 4. Página actual en la barra lateral ----------
  var ruta = location.pathname.replace(/\/+$/, '');
  var mejor = null;
  Array.prototype.forEach.call(document.querySelectorAll('.lateral-nav a'), function (enlace) {
    var destino = (enlace.getAttribute('href') || '').replace(/\/+$/, '');
    if (destino && (ruta === destino || ruta.indexOf(destino + '/') === 0)) {
      // Si varias coinciden gana la más específica (la de ruta más larga).
      if (!mejor || destino.length > mejor.destino.length) { mejor = { enlace: enlace, destino: destino }; }
    }
  });
  if (mejor) { mejor.enlace.setAttribute('aria-current', 'page'); }

  // ---------- 5. Menú lateral en pantallas pequeñas ----------
  function menu(abrir) { document.body.classList.toggle('menu-abierto', abrir); }
  document.addEventListener('click', function (evento) {
    if (evento.target.closest('[data-abrir-menu]')) { menu(true); }
    else if (evento.target.closest('[data-cerrar-menu]') || evento.target.closest('.lateral-nav a')) { menu(false); }
  });

  // ---------- 6. Menús flotantes del encabezado ----------
  function cerrarFlotantes(salvo) {
    Array.prototype.forEach.call(document.querySelectorAll('.flotante.abierto'), function (panel) {
      if (panel === salvo) { return; }
      panel.classList.remove('abierto');
      var boton = document.querySelector('[data-flotante="' + panel.id + '"]');
      if (boton) { boton.setAttribute('aria-expanded', 'false'); }
    });
  }
  document.addEventListener('click', function (evento) {
    var boton = evento.target.closest('[data-flotante]');
    if (boton) {
      var panel = document.getElementById(boton.getAttribute('data-flotante'));
      if (!panel) { return; }
      cerrarFlotantes(panel);
      var abierto = panel.classList.toggle('abierto');
      boton.setAttribute('aria-expanded', String(abierto));
    } else if (!evento.target.closest('.flotante')) {
      cerrarFlotantes(null);
    }
  });
  document.addEventListener('keydown', function (evento) {
    if (evento.key === 'Escape') { cerrarFlotantes(null); menu(false); }
  });

  // ---------- 7. Estado de los servicios en vivo ----------
  // Nombres con los que cada módulo se muestra a la persona que usa la aplicación.
  var NOMBRES = { usuarios: 'Usuarios y accesos', catalogo: 'Catálogo', inventario: 'Inventario', despachos: 'Despachos', portal: 'Aplicación web' };

  function pintarEstado(lista) {
    var arriba = lista.filter(function (s) { return s.arriba; }).length;
    var total = lista.length;
    var todos = arriba === total;

    var valor = document.querySelector('[data-estado-total]');
    var etiqueta = document.querySelector('[data-estado-etiqueta]');
    var circulo = document.querySelector('[data-estado-circulo]');
    if (valor) { valor.textContent = todos ? 'Operativo' : (arriba <= 1 ? 'Sin conexión' : 'Parcial'); }
    if (etiqueta) {
      etiqueta.className = 'etiqueta ' + (todos ? 'ok' : (arriba >= total - 1 ? 'aviso' : 'mal'));
      etiqueta.textContent = todos ? 'todo en línea' : (total - arriba) + (total - arriba === 1 ? ' módulo caído' : ' módulos caídos');
    }
    if (circulo) { circulo.classList.toggle('rojo', !todos); }

    var contenedor = document.querySelector('[data-estado-lista]');
    if (contenedor) {
      contenedor.textContent = '';
      lista.forEach(function (s) {
        var fila = document.createElement('div');
        fila.className = 'fila-servicio';
        var punto = document.createElement('span');
        punto.className = 'punto ' + (s.arriba ? 'arriba' : 'abajo');
        var nombre = document.createElement('span');
        nombre.textContent = NOMBRES[s.nombre] || s.nombre;
        var estado = document.createElement('small');
        estado.textContent = s.arriba ? 'en línea' : 'sin respuesta';
        fila.appendChild(punto); fila.appendChild(nombre); fila.appendChild(estado);
        contenedor.appendChild(fila);
      });
    }

    // Piezas del tablero que muestran el estado de un servicio concreto
    lista.forEach(function (s) {
      Array.prototype.forEach.call(document.querySelectorAll('[data-servicio="' + s.nombre + '"]'), function (el) {
        el.classList.toggle('arriba', s.arriba);
        el.classList.toggle('abajo', !s.arriba);
        var texto = el.querySelector('[data-servicio-texto]');
        if (texto) { texto.textContent = s.arriba ? 'en línea' : 'sin respuesta'; }
      });
    });
  }

  function consultarEstado() {
    if (document.hidden) { return; }
    fetch('/portal/estado', { headers: { 'Accept': 'application/json' }, credentials: 'same-origin' })
      .then(function (r) { return r.ok ? r.json() : Promise.reject(new Error('estado ' + r.status)); })
      .then(pintarEstado)
      .catch(function () { /* sesión vencida o portal reiniciándose: se reintenta en el próximo ciclo */ });
  }
  if (document.querySelector('[data-estado-total]')) {
    consultarEstado();
    setInterval(consultarEstado, 15000);
    document.addEventListener('visibilitychange', function () { if (!document.hidden) { consultarEstado(); } });
  }

  // ---------- 9. Filtro rápido de tablas pequeñas ----------
  // <input data-filtrar="idDeLaTabla"> oculta las filas (tr con atributo data-fila) que no contienen el texto escrito.
  document.addEventListener('input', function (evento) {
    var campo = evento.target.closest('[data-filtrar]');
    if (!campo) { return; }
    var tabla = document.getElementById(campo.getAttribute('data-filtrar'));
    if (!tabla) { return; }
    var texto = campo.value.trim().toLowerCase();
    var visibles = 0;
    Array.prototype.forEach.call(tabla.querySelectorAll('tbody tr[data-fila]'), function (fila) {
      var coincide = !texto || fila.textContent.toLowerCase().indexOf(texto) !== -1;
      fila.hidden = !coincide;
      if (coincide) { visibles++; }
    });
    var contador = tabla.closest('.tabla-contenedor') && tabla.closest('.tabla-contenedor').querySelector('.contador');
    if (contador && texto) { contador.textContent = visibles + ' resultado' + (visibles === 1 ? '' : 's'); }
  });

  // ---------- 10. Filtros que se aplican solos ----------
  // <select data-autoenviar> o <input type="checkbox" data-autoenviar>: al cambiar, se envía el formulario que lo contiene.
  document.addEventListener('change', function (evento) {
    var campo = evento.target.closest('[data-autoenviar]');
    if (campo && campo.form) { campo.form.requestSubmit(); }
  });

  // ---------- 8. Cifras que cuentan ----------
  function contar(elemento) {
    var destino = parseFloat(elemento.getAttribute('data-contar'));
    if (isNaN(destino)) { return; }
    var decimales = parseInt(elemento.getAttribute('data-decimales') || '0', 10);
    var prefijo = elemento.getAttribute('data-prefijo') || '';
    var sufijo = elemento.getAttribute('data-sufijo') || '';
    var formato = new Intl.NumberFormat('es-CO', { minimumFractionDigits: decimales, maximumFractionDigits: decimales });
    function mostrar(valor) { elemento.textContent = prefijo + formato.format(valor) + sufijo; }
    if (sinMovimiento || destino === 0) { mostrar(destino); return; }
    var inicio = null;
    var duracion = 900;
    function paso(ahora) {
      if (inicio === null) { inicio = ahora; }
      var t = Math.min(1, (ahora - inicio) / duracion);
      var suave = 1 - Math.pow(1 - t, 3);            // desacelera al final
      mostrar(destino * suave);
      if (t < 1) { requestAnimationFrame(paso); } else { mostrar(destino); }
    }
    requestAnimationFrame(paso);
  }
  Array.prototype.forEach.call(document.querySelectorAll('[data-contar]'), contar);
})();

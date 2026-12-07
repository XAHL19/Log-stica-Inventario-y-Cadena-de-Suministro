/*
 * Formularios de entradas, salidas, transferencias y despachos.
 *
 *  1. Editor de productos (fragments/lineas.html): agregar y quitar filas, renumerar los campos para que Spring los
 *     reciba como lista (lineas[0].productoId, lineas[1].productoId...), proponer el valor por unidad del producto
 *     elegido (su precio de compra en las entradas, su precio de venta en los despachos), calcular subtotales y
 *     totales, y avisar cuando la cantidad pedida supera lo que hay en la bodega.
 *  2. Campos que solo se ven en ciertos casos:  data-visible-si="tipo=VENTA"  muestra el bloque cuando el campo
 *     "tipo" vale VENTA (y lo desactiva si no, para que no se envíe).
 *  3. Bodegas distintas:  <select data-distinta-de="bodegaOrigenId">  impide elegir la misma bodega en los dos lados.
 *  4. Dirección sugerida:  <select data-direccion-destino="direccionEntrega">  copia la dirección del cliente elegido
 *     (atributo data-direccion de cada opción) en ese campo, mientras la persona no lo haya escrito a mano.
 *
 * Todo esto es comodidad: el servidor vuelve a validar y a calcular cada dato antes de guardar.
 */
(function () {
  'use strict';

  var formatoNumero = new Intl.NumberFormat('es-CO', { maximumFractionDigits: 2 });
  function dinero(valor) { return '$ ' + formatoNumero.format(valor); }
  function numero(texto) { var n = parseFloat(texto); return isNaN(n) ? 0 : n; }
  function lista(nodos) { return Array.prototype.slice.call(nodos); }

  // ---------- 1. Editor de productos ----------
  function iniciarEditor(editor) {
    var formulario = editor.closest('form');
    var cuerpo = editor.querySelector('[data-lineas-cuerpo]');
    var conValor = editor.getAttribute('data-con-valor') === 'true';
    var tasaIva = parseFloat(editor.getAttribute('data-tasa-iva')) || 0;
    var stock = {};
    try { stock = JSON.parse(editor.getAttribute('data-stock') || '{}'); } catch (e) { stock = {}; }
    var selectorBodega = formulario ? formulario.querySelector('select[data-bodega-stock]') : null;

    function filas() { return lista(cuerpo.querySelectorAll('tr[data-linea]')); }

    function poner(selector, texto) {
      var nodo = editor.querySelector(selector);
      if (nodo) { nodo.textContent = texto; }
    }

    /** Spring espera lineas[0], lineas[1]... sin saltos: se renumeran al agregar o quitar filas. */
    function renumerar() {
      var todas = filas();
      todas.forEach(function (fila, i) {
        lista(fila.querySelectorAll('[name]')).forEach(function (campo) {
          campo.name = campo.name.replace(/^lineas\[\d+\]/, 'lineas[' + i + ']');
          if (campo.id) { campo.id = campo.id.replace(/^lineas\d+\./, 'lineas' + i + '.'); }
        });
      });
      lista(cuerpo.querySelectorAll('[data-quitar-linea]')).forEach(function (boton) {
        boton.disabled = todas.length === 1;     // siempre queda al menos una fila
      });
    }

    function actualizarFila(fila, cambioElProducto) {
      var producto = fila.querySelector('[data-producto]');
      var opcion = producto.options[producto.selectedIndex];
      var cantidad = fila.querySelector('[data-cantidad]');
      var valor = fila.querySelector('[data-valor-unitario]');

      // El valor por unidad se propone con el precio que tiene el producto en el catálogo (el de compra o el de venta,
      // según el documento), pero solo si el usuario no lo ha cambiado a mano.
      if (valor) {
        var sugerido = opcion && opcion.getAttribute('data-valor-sugerido') ? opcion.getAttribute('data-valor-sugerido') : '';
        if (cambioElProducto && (valor.value === '' || valor.value === fila.dataset.valorSugerido)) {
          valor.value = sugerido;
        }
        fila.dataset.valorSugerido = sugerido;
      }

      // Unidades disponibles en la bodega elegida.
      var disponible = fila.querySelector('[data-disponible]');
      var excede = false;
      if (disponible) {
        var bodega = selectorBodega ? selectorBodega.value : '';
        if (!bodega || !producto.value) {
          disponible.textContent = '—';
        } else {
          var unidades = (stock[bodega] && stock[bodega][producto.value]) || 0;
          disponible.textContent = formatoNumero.format(unidades);
          excede = numero(cantidad.value) > unidades;
        }
      }
      fila.classList.toggle('excede', excede);

      var subtotal = fila.querySelector('[data-subtotal]');
      if (subtotal) {
        subtotal.textContent = producto.value && cantidad.value !== ''
          ? dinero(numero(cantidad.value) * numero(valor ? valor.value : 0)) : '—';
      }
    }

    function totales() {
      var unidades = 0, subtotal = 0;
      filas().forEach(function (fila) {
        var cantidad = numero(fila.querySelector('[data-cantidad]').value);
        var valor = fila.querySelector('[data-valor-unitario]');
        unidades += cantidad;
        subtotal += cantidad * (valor ? numero(valor.value) : 0);
      });
      poner('[data-total-unidades]', formatoNumero.format(unidades));
      if (conValor) {
        var iva = Math.round(subtotal * tasaIva * 100) / 100;
        poner('[data-total-subtotal]', dinero(subtotal));
        poner('[data-total-iva]', dinero(iva));
        poner('[data-total-total]', dinero(subtotal + iva));
      }
      var aviso = editor.querySelector('[data-aviso-stock]');
      if (aviso) { aviso.hidden = !filas().some(function (fila) { return fila.classList.contains('excede'); }); }
    }

    function refrescarTodo() {
      filas().forEach(function (fila) { actualizarFila(fila, false); });
      totales();
    }

    function agregar() {
      var nueva = filas()[0].cloneNode(true);
      lista(nueva.querySelectorAll('input')).forEach(function (campo) { campo.value = ''; campo.classList.remove('invalido'); });
      lista(nueva.querySelectorAll('select')).forEach(function (campo) { campo.selectedIndex = 0; campo.classList.remove('invalido'); });
      lista(nueva.querySelectorAll('.error')).forEach(function (error) { error.remove(); });
      nueva.classList.remove('excede');
      delete nueva.dataset.valorSugerido;
      cuerpo.appendChild(nueva);
      renumerar();
      actualizarFila(nueva, false);
      totales();
      nueva.querySelector('[data-producto]').focus();
    }

    function quitar(fila) {
      if (filas().length > 1) { fila.remove(); }
      renumerar();
      totales();
    }

    cuerpo.addEventListener('input', function (evento) {
      var fila = evento.target.closest('tr[data-linea]');
      if (fila) { actualizarFila(fila, false); totales(); }
    });
    cuerpo.addEventListener('change', function (evento) {
      var fila = evento.target.closest('tr[data-linea]');
      if (fila) { actualizarFila(fila, evento.target.hasAttribute('data-producto')); totales(); }
    });
    cuerpo.addEventListener('click', function (evento) {
      var boton = evento.target.closest('[data-quitar-linea]');
      if (boton) { quitar(boton.closest('tr[data-linea]')); }
    });
    editor.querySelector('[data-agregar-linea]').addEventListener('click', agregar);
    if (selectorBodega) { selectorBodega.addEventListener('change', refrescarTodo); }

    renumerar();
    refrescarTodo();
  }

  // ---------- 2. Campos condicionales ----------
  function iniciarCondicionales(formulario) {
    lista(formulario.querySelectorAll('[data-visible-si]')).forEach(function (bloque) {
      var partes = bloque.getAttribute('data-visible-si').split('=');
      var control = formulario.elements[partes[0]];
      if (!control) { return; }
      function aplicar() {
        var visible = control.value === partes[1];
        bloque.hidden = !visible;
        lista(bloque.querySelectorAll('input, select, textarea')).forEach(function (campo) { campo.disabled = !visible; });
      }
      control.addEventListener('change', aplicar);
      aplicar();
    });
  }

  // ---------- 3. Bodegas distintas (origen y destino de una transferencia) ----------
  function iniciarDistintas(formulario) {
    lista(formulario.querySelectorAll('select[data-distinta-de]')).forEach(function (destino) {
      var origen = formulario.elements[destino.getAttribute('data-distinta-de')];
      if (!origen) { return; }
      function aplicar() {
        lista(destino.options).forEach(function (opcion) { opcion.disabled = !!opcion.value && opcion.value === origen.value; });
        lista(origen.options).forEach(function (opcion) { opcion.disabled = !!opcion.value && opcion.value === destino.value; });
      }
      origen.addEventListener('change', aplicar);
      destino.addEventListener('change', aplicar);
      aplicar();
    });
  }

  // ---------- 4. Dirección sugerida (la del cliente que se elige en un despacho) ----------
  function iniciarDireccion(formulario) {
    lista(formulario.querySelectorAll('select[data-direccion-destino]')).forEach(function (selector) {
      var campo = formulario.elements[selector.getAttribute('data-direccion-destino')];
      if (!campo) { return; }
      var sugerida = '';
      function aplicar() {
        var opcion = selector.options[selector.selectedIndex];
        var nueva = opcion && opcion.getAttribute('data-direccion') ? opcion.getAttribute('data-direccion') : '';
        // Solo se reemplaza si está vacío o si todavía tiene la dirección que se puso sola: lo escrito a mano se respeta.
        if (campo.value === '' || campo.value === sugerida) {
          campo.value = nueva;
        }
        sugerida = nueva;
      }
      selector.addEventListener('change', aplicar);
      // Al abrir el formulario con un cliente ya elegido (por ejemplo, tras un error) solo se recuerda la sugerencia.
      var inicial = selector.options[selector.selectedIndex];
      sugerida = inicial && inicial.getAttribute('data-direccion') ? inicial.getAttribute('data-direccion') : '';
    });
  }

  lista(document.querySelectorAll('[data-editor-lineas]')).forEach(iniciarEditor);
  lista(document.querySelectorAll('form')).forEach(function (formulario) {
    iniciarCondicionales(formulario);
    iniciarDistintas(formulario);
    iniciarDireccion(formulario);
  });
})();

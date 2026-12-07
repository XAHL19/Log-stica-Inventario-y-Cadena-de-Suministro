/*
 * Transiciones entre páginas. El efecto lo declara el CSS (@view-transition); este archivo solo atiende las
 * promesas de la transición. Si el navegador la omite (pestaña oculta, animaciones reducidas, página que todavía
 * no terminó de cargar...), esas promesas se rechazan y, sin un "catch", cada cambio de página dejaría un
 * "Uncaught (in promise)" en la consola.
 *
 * Se carga en el <head> (no al final del <body>) para quedar registrado ANTES de que el navegador dispare
 * "pagereveal", que ocurre antes de dibujar la primera imagen de la página nueva.
 */
(function () {
  'use strict';
  ['pageswap', 'pagereveal'].forEach(function (nombre) {
    window.addEventListener(nombre, function (evento) {
      var transicion = evento.viewTransition;
      if (transicion) {
        transicion.ready.catch(function () {});
        transicion.finished.catch(function () {});
        transicion.updateCallbackDone.catch(function () {});
      }
    });
  });
})();

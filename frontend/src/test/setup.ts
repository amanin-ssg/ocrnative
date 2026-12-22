import "@testing-library/jest-dom/vitest";
import * as axeMatchers from "vitest-axe/matchers";
import { cleanup } from "@testing-library/react";
import { afterEach, expect } from "vitest";
import { startDsfr } from "../shared/dsfr/startDsfr";

expect.extend(axeMatchers);

// Les tests d'adaptateurs qui choisissent l'environnement node n'ont pas de DOM.
const avecDom = typeof window !== "undefined";

// jsdom n'implémente pas le canvas qu'axe-core sonde pour les contrastes :
// on le déclare absent plutôt que de laisser jsdom l'annoncer à chaque test.
if (avecDom) {
  HTMLCanvasElement.prototype.getContext = () => null;
  // jsdom n'implémente pas non plus le défilement : sans effet ici, espionné par les tests.
  Element.prototype.scrollIntoView = () => undefined;
  // jsdom n'implémente ni les URL d'objet ni les fenêtres modales natives : versions minimales,
  // espionnées par les tests (une URL par Blob ; showModal/close basculent l'attribut open).
  let urlsCreees = 0;
  URL.createObjectURL = () => `blob:http://localhost/${String(++urlsCreees)}`;
  URL.revokeObjectURL = () => undefined;
  HTMLDialogElement.prototype.showModal = function (this: HTMLDialogElement) {
    this.setAttribute("open", "");
  };
  HTMLDialogElement.prototype.close = function (this: HTMLDialogElement) {
    if (!this.hasAttribute("open")) return;
    this.removeAttribute("open");
    this.dispatchEvent(new Event("close"));
  };
  startDsfr();
}

afterEach(() => {
  cleanup();
});

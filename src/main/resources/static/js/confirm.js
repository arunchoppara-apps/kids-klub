export function bindConfirmModals() {
  document.querySelectorAll("[data-kk-confirm]").forEach((trigger) => {
    trigger.addEventListener("click", (event) => {
      const message = trigger.getAttribute("data-kk-confirm");
      if (message && !window.confirm(message)) {
        event.preventDefault();
      }
    });
  });
}

document.addEventListener("DOMContentLoaded", () => bindConfirmModals());
function readFlashToasts() {
  const node = document.querySelector("[data-kk-flash]");
  if (!node) {
    return;
  }
  const success = node.dataset.kkSuccess;
  const error = node.dataset.kkError;
  if (success) {
    window.dispatchEvent(new CustomEvent("kk:toast", { detail: { tone: "success", message: success } }));
  }
  if (error) {
    window.dispatchEvent(new CustomEvent("kk:toast", { detail: { tone: "danger", message: error } }));
  }
}

readFlashToasts();
export {};
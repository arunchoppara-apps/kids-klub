export function markInvalidFields(form) {
  form.querySelectorAll(".is-invalid").forEach((el) => el.classList.remove("is-invalid"));
  form.querySelectorAll("[aria-invalid='true']").forEach((el) => {
    el.classList.add("is-invalid");
  });
}

document.addEventListener("DOMContentLoaded", () => {
  document.querySelectorAll("form[data-kk-validate]").forEach((form) => {
    form.addEventListener("submit", () => markInvalidFields(form));
  });
});
const activeScreenshot = document.getElementById("active-screenshot");

document.querySelectorAll(".tab-btn").forEach((btn) => {
  btn.addEventListener("click", () => {
    document.querySelectorAll(".tab-btn").forEach((b) => b.classList.remove("active"));
    btn.classList.add("active");
    if (activeScreenshot) {
      activeScreenshot.src = btn.dataset.src;
      activeScreenshot.alt = btn.dataset.alt || "App screenshot";
    }
  });
});

const dismissGroup = document.getElementById("dismiss-toggle-group");

document.querySelectorAll(".toggle-group").forEach((group) => {
  group.querySelectorAll(".ui-chip").forEach((chip) => {
    chip.addEventListener("click", () => {
      group.querySelectorAll(".ui-chip").forEach((c) => c.classList.remove("active"));
      chip.classList.add("active");
      if (group.dataset.toggleGroup === "urgency" && dismissGroup) {
        dismissGroup.style.display = chip.dataset.urgency === "gentle" ? "none" : "";
      }
    });
  });
});

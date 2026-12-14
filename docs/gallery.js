const preview = document.querySelector("#gallery-preview");
const caption = document.querySelector("#gallery-caption");
const expand = document.querySelector("#gallery-expand");
const choices = document.querySelectorAll("[data-shot]");
const lightbox = document.querySelector("#lightbox");
const zoomedImage = lightbox.querySelector("img");

function plainClick(event) {
  return event.button === 0 && !event.metaKey && !event.ctrlKey && !event.shiftKey && !event.altKey;
}

for (const choice of choices) {
  choice.addEventListener("click", event => {
    if (!plainClick(event)) return;
    event.preventDefault();

    for (const otherChoice of choices) otherChoice.removeAttribute("aria-current");
    choice.setAttribute("aria-current", "true");
    caption.textContent = choice.dataset.caption;
    expand.href = choice.href;

    if (choice.dataset.shot === "video") {
      const video = document.createElement("video");
      video.controls = true;
      video.playsInline = true;
      video.preload = "metadata";
      video.poster = choice.dataset.poster;
      video.src = choice.href;
      preview.replaceChildren(video);
      expand.removeAttribute("data-zoom");
      expand.textContent = "Video öffnen";
      return;
    }

    const link = document.createElement("a");
    link.className = "gallery-image-link";
    link.href = choice.href;
    link.dataset.zoom = "";
    link.dataset.alt = choice.dataset.alt;
    const image = document.createElement("img");
    image.src = choice.href;
    image.alt = choice.dataset.alt;
    link.append(image);
    preview.replaceChildren(link);
    expand.dataset.zoom = "";
    expand.dataset.alt = choice.dataset.alt;
    expand.textContent = "Vergrößern ↗";
  });
}

document.addEventListener("click", event => {
  const link = event.target.closest("a[data-zoom]");
  if (!link || !plainClick(event) || typeof lightbox.showModal !== "function") return;
  event.preventDefault();
  zoomedImage.src = link.href;
  zoomedImage.alt = link.dataset.alt;
  lightbox.showModal();
});

lightbox.addEventListener("click", event => {
  if (event.target === lightbox) lightbox.close();
});

lightbox.addEventListener("close", () => zoomedImage.removeAttribute("src"));

if (navigator.clipboard?.writeText) {
  for (const button of document.querySelectorAll(".copy-hash")) {
    const details = button.closest("details");
    const status = details.querySelector(".copy-status");
    button.hidden = false;
    button.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText(details.querySelector("code").textContent);
        status.textContent = "Kopiert";
      } catch {
        status.textContent = "Bitte die Prüfsumme manuell kopieren.";
      }
    });
  }
}

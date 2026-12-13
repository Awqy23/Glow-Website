const stage = document.querySelector('#gallery-preview');
const caption = document.querySelector('#gallery-caption');
const expand = document.querySelector('#gallery-expand');
const shots = document.querySelectorAll('[data-shot]');
const lightbox = document.querySelector('#lightbox');
const lightboxImage = lightbox?.querySelector('img');

for (const shot of shots) {
  shot.addEventListener('click', event => {
    if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
    event.preventDefault();

    let preview;
    if (shot.dataset.shot === 'video') {
      preview = document.createElement('video');
      preview.src = shot.href;
      preview.controls = true;
      preview.playsInline = true;
      preview.preload = 'metadata';
      preview.poster = shot.dataset.poster;
      preview.setAttribute('aria-label', shot.dataset.caption);
      expand.hidden = true;
    } else {
      preview = document.createElement('a');
      preview.href = shot.href;
      preview.className = 'gallery-image-link';
      preview.dataset.zoom = '';
      preview.dataset.alt = shot.dataset.alt;
      const image = new Image(Number(shot.dataset.width), Number(shot.dataset.height));
      image.src = shot.href;
      image.alt = shot.dataset.alt;
      preview.append(image);
      expand.hidden = false;
      expand.href = shot.href;
      expand.dataset.alt = shot.dataset.alt;
    }

    stage.querySelector('video')?.pause();
    stage.replaceChildren(preview);
    caption.textContent = shot.dataset.caption;
    document.querySelector('[data-shot][aria-current]')?.removeAttribute('aria-current');
    shot.setAttribute('aria-current', 'true');
  });
}

if (lightbox && lightboxImage && typeof lightbox.showModal === 'function') {
  document.addEventListener('click', event => {
    const link = event.target.closest('a[data-zoom]');
    if (!link || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
    event.preventDefault();

    lightboxImage.src = link.href;
    lightboxImage.alt = link.dataset.alt || '';
    lightbox.showModal();
  });

  lightbox.addEventListener('click', event => {
    if (event.target === lightbox) lightbox.close();
  });
  lightbox.addEventListener('close', () => lightboxImage.removeAttribute('src'));
}

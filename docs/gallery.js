const lightbox = document.querySelector('.lightbox');
const preview = lightbox.querySelector('img');
const caption = lightbox.querySelector('#preview-title');

if (typeof lightbox.showModal === 'function') {
  document.querySelectorAll('[data-preview]').forEach((link) => {
    link.addEventListener('click', (event) => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;

      event.preventDefault();
      preview.src = link.href;
      preview.alt = link.querySelector('img')?.alt || link.dataset.caption;
      caption.textContent = link.dataset.caption;
      lightbox.showModal();
    });
  });
  lightbox.addEventListener('click', (event) => {
    if (event.target === lightbox) lightbox.close();
  });
  lightbox.addEventListener('close', () => preview.removeAttribute('src'));
}

const motion = window.matchMedia('(prefers-reduced-motion: reduce)');
const dialog = document.querySelector('.lightbox');
const dialogImage = dialog.querySelector('img');
const dialogCaption = dialog.querySelector('#preview-title');
const preview = document.querySelector('.gallery-preview');
const featuredImage = preview.querySelector('img');
const featuredCaption = document.querySelector('.gallery-caption');
const shots = document.querySelectorAll('[data-shot]');
const stage = document.querySelector('.hero-stage');

function isPlainClick(event) {
  return event.button === 0 && !event.ctrlKey && !event.metaKey && !event.shiftKey && !event.altKey;
}

if (typeof dialog.showModal === 'function') {
  document.querySelectorAll('[data-preview]').forEach((link) => {
    link.addEventListener('click', (event) => {
      if (!isPlainClick(event)) return;

      event.preventDefault();
      dialogImage.src = link.href;
      dialogImage.alt = link.querySelector('img')?.alt || link.dataset.caption;
      dialogCaption.textContent = link.dataset.caption;
      dialog.showModal();
    });
  });
  dialog.addEventListener('click', (event) => {
    if (event.target === dialog) dialog.close();
  });
  dialog.addEventListener('close', () => dialogImage.removeAttribute('src'));
}

shots.forEach((shot) => {
  shot.addEventListener('click', (event) => {
    if (!isPlainClick(event)) return;

    event.preventDefault();
    if (shot.hasAttribute('aria-current')) return;

    shots.forEach((item) => item.removeAttribute('aria-current'));
    shot.setAttribute('aria-current', 'true');
    const caption = shot.dataset.caption;
    preview.href = shot.href;
    preview.dataset.caption = caption;
    featuredImage.src = shot.href;
    featuredImage.alt = caption;
    featuredCaption.textContent = caption;
    if (!motion.matches && typeof featuredImage.animate === 'function') {
      featuredImage.getAnimations().forEach((animation) => animation.cancel());
      featuredImage.animate([{ opacity: 0.35 }, { opacity: 1 }], { duration: 300, easing: 'ease-out' });
    }
  });
});

if (!motion.matches && 'IntersectionObserver' in window) {
  const reveals = new IntersectionObserver((entries, observer) => {
    entries.forEach((entry) => {
      if (!entry.isIntersecting) return;

      entry.target.classList.add('is-visible');
      observer.unobserve(entry.target);
    });
  }, { threshold: 0.1 });

  document.querySelectorAll('.reveal').forEach((item) => {
    if (item.getBoundingClientRect().top < window.innerHeight * 0.9) return;

    item.classList.add('will-reveal');
    reveals.observe(item);
  });
}

if (!motion.matches && window.matchMedia('(hover: hover) and (pointer: fine)').matches) {
  let frame = 0;
  stage.addEventListener('pointermove', (event) => {
    cancelAnimationFrame(frame);
    frame = requestAnimationFrame(() => {
      const area = stage.getBoundingClientRect();
      const x = (event.clientX - area.left) / area.width - 0.5;
      const y = (event.clientY - area.top) / area.height - 0.5;
      stage.style.setProperty('--tilt-x', `${-y * 5}deg`);
      stage.style.setProperty('--tilt-y', `${x * 6}deg`);
    });
  });
  stage.addEventListener('pointerleave', () => {
    cancelAnimationFrame(frame);
    stage.style.removeProperty('--tilt-x');
    stage.style.removeProperty('--tilt-y');
  });
}

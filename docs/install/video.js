// 움직이는 앱 화면(.film): 보일 때만 받아서 소리 없이 되풀이하고, 안 보이면 멈춘다. 이 파일이 없으면 브라우저의 재생 단추로 본다.
// "움직임 줄이기"나 데이터 절약이면 재생 단추를 누를 때까지 첫 장만 보인다. 영상 만들기: i30pd_port/app/preview/video_preview.sh
(() => {
  const ko = document.documentElement.lang !== 'en', still = matchMedia('(prefers-reduced-motion:reduce)'), less = matchMedia('(prefers-reduced-data:reduce)');
  const quiet = () => still.matches || less.matches || !!(navigator.connection && navigator.connection.saveData);
  for (const film of document.querySelectorAll('.film')) {
    const v = film.querySelector('video'), names = [...film.querySelectorAll('[data-video]')], go = film.querySelector('.go');
    let want = !quiet(), seen = false;
    const run = () => { if (want && seen && !document.hidden) v.play().catch(() => {}); else v.pause(); };   // 막히면(저전력 모드) 첫 장과 재생 단추
    const face = () => { film.classList.toggle('on', !v.paused); go.setAttribute('aria-label', v.paused ? (ko ? '재생' : 'Play') : (ko ? '멈춤' : 'Pause')); };
    const flip = () => { want = v.paused; run(); };
    v.controls = false; v.muted = true; film.querySelector('.films').hidden = false;
    go.onclick = v.onclick = flip; v.onplay = v.onpause = face;
    for (const b of names) b.onclick = () => {
      if (b.getAttribute('aria-pressed') === 'true') return;
      for (const o of names) o.setAttribute('aria-pressed', o === b);
      v.poster = b.dataset.poster; v.setAttribute('aria-label', b.dataset.alt); v.src = b.dataset.video; face(); run();
    };
    new IntersectionObserver(e => { seen = e[e.length - 1].isIntersecting; run(); }, { threshold: .4 }).observe(v);
    document.addEventListener('visibilitychange', run);
    still.addEventListener('change', () => { want = !quiet(); run(); });
    face();
  }
})();

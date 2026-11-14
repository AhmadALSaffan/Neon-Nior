/* Neon Noir helpers for clips: extra icons in the engine's set, wordmark, typing, result cards. */
(function(){
const M = window.M;

// Extra 24-grid stroke icons (Lucide-style, ISC). Same stroke rules as M.IC.
Object.assign(M.IC, {
  bookmark:['M19 21l-7-4-7 4V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2Z'],
  star:['M12 2l3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1Z'],
  film:['M4 3h16a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1Z','M7 3v18','M17 3v18','M3 7.5h4','M3 12h18','M3 16.5h4','M17 7.5h4','M17 16.5h4'],
  snow:['M12 2v20','M4.9 4.9l14.2 14.2','M2 12h20','M4.9 19.1 19.1 4.9','M9 4l3 3 3-3','M9 20l3-3 3 3'],
  filter:['M3 5h18','M6 12h12','M10 19h4'],
  globe:['M12 22a10 10 0 1 0 0-20 10 10 0 0 0 0 20Z','M2 12h20','M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10Z'],
  library:['M4 4v16','M9 4v16','M14 5l5 14'],
});

const STAR = '<svg viewBox="0 0 24 24"><path d="M12,2L15,8H22L13,12L22,16H15L12,22L9,16H2L11,12L2,8H9L12,2Z" fill="#D6263A"/></svg>';

window.N = {
  star: STAR,
  wordmark(size){ return `<span class="wordmark" style="font-size:${size}px">${STAR}<span>Neon Noir</span></span>`; },
  typed(text, t, t0, cps){ const chars=[...text]; const n=Math.max(0,Math.min(chars.length,Math.floor((t-t0)*cps))); return chars.slice(0,n).join(''); },
  caret(t){ return (Math.floor(t/0.45)%2===0)?1:0; },
};
})();

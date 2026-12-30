/* DeltaX visual tour v1. Read-only presentation of existing live panels. */
(function(){
  'use strict';
  const script=document.currentScript;
  if(!script||!script.dataset.dxTour)return;
  const selectors=script.dataset.dxTour.split('|').map(x=>x.trim()).filter(Boolean);
  const seconds=Math.max(5,Math.min(12,Number(script.dataset.dxSeconds)||7));
  function startWhenReady(){
    const header=document.querySelector(script.dataset.dxHost||'header');
    if(!header||document.getElementById('dx-tour-launch'))return;
    const reduced=matchMedia('(prefers-reduced-motion: reduce)');
    const style=document.createElement('style');style.id='dx-tour-style';style.textContent=`
      #dx-tour-launch{font:600 12px system-ui,sans-serif;border:1px solid #82a28e;border-radius:9px;padding:7px 11px;background:#1a3b30;color:#f3f6ed;cursor:pointer;white-space:nowrap}
      #dx-tour-launch:hover,#dx-tour-launch:focus-visible{outline:2px solid #d9bf79;outline-offset:2px}
      #dx-tour-hud{position:fixed;z-index:9999;left:50%;bottom:max(14px,env(safe-area-inset-bottom));transform:translateX(-50%);width:min(720px,calc(100vw - 24px));padding:10px 12px;border-radius:14px;background:#102b27f5;color:#f3f7ec;border:1px solid #7c9b87;box-shadow:0 12px 50px #0007;box-sizing:border-box;display:grid;grid-template-columns:minmax(0,1fr) auto;gap:6px 10px;align-items:center;font:13px/1.4 system-ui,sans-serif}
      #dx-tour-hud[hidden]{display:none!important}
      #dx-tour-name{font-weight:700;overflow-wrap:anywhere;color:#f2e9c8}
      #dx-tour-counter{font-size:11px;color:#b5cbbf;font-variant-numeric:tabular-nums}
      #dx-tour-progress{width:100%;height:7px;accent-color:#bce0a8;grid-column:1/-1}
      #dx-tour-hud .dx-tour-actions{display:flex;gap:6px;flex-wrap:wrap;justify-content:flex-end}
      #dx-tour-hud button{font:600 12px system-ui,sans-serif;background:#203d33;color:#f3f7ed;border:1px solid #648673;border-radius:8px;padding:7px 10px;cursor:pointer}
      #dx-tour-hud button:focus-visible{outline:2px solid #f3d98d;outline-offset:2px}
      .dx-tour-candidate{transition:opacity .45s,outline-color .45s,box-shadow .45s}
      body.dx-tour-playing .dx-tour-candidate:not(.dx-tour-focus){opacity:.38}
      body.dx-tour-playing .dx-tour-focus{outline:2px solid #e0c887;outline-offset:3px;box-shadow:0 0 0 5px #e0c88722,0 8px 26px #0003}
      @media(prefers-reduced-motion:reduce){.dx-tour-candidate{transition:none!important}}
      @media(max-width:600px){#dx-tour-hud{grid-template-columns:1fr;bottom:8px;padding:9px}#dx-tour-hud .dx-tour-actions{justify-content:flex-start}#dx-tour-progress{grid-column:1}}
      @media print{#dx-tour-launch,#dx-tour-hud{display:none!important}}
    `;document.head.append(style);
    const launch=document.createElement('button');launch.id='dx-tour-launch';launch.type='button';launch.textContent='Recorrido visual';header.append(launch);
    const hud=document.createElement('div');hud.id='dx-tour-hud';hud.hidden=true;hud.setAttribute('role','region');hud.setAttribute('aria-label','Controles del recorrido');
    const labels=document.createElement('div'),name=document.createElement('div'),counter=document.createElement('div');
    name.id='dx-tour-name';name.setAttribute('aria-live','polite');counter.id='dx-tour-counter';labels.append(name,counter);
    const actions=document.createElement('div');actions.className='dx-tour-actions';
    function button(n,cb){const b=document.createElement('button');b.type='button';b.textContent=n;b.addEventListener('click',cb);actions.append(b);return b}
    let active=false,paused=false,items=[],index=0,elapsed=0,last=0,raf=0,previousScroll=null,previousFocus=null,scrolls=[];
    function collect(){const out=[];for(const sel of selectors){try{for(const e of document.querySelectorAll(sel)){if(!e.hidden&&e.getClientRects().length&&getComputedStyle(e).visibility!=='hidden'&&!out.some(x=>x===e||x.contains(e)||e.contains(x)))out.push(e)}}catch{}}
      return out;
    }
    function title(e){
      let h=e.matches('h1,h2,h3')?e:e.querySelector('h1,h2,h3');
      return (h?.textContent||e.getAttribute('aria-label')||e.dataset.dxTitle||'Panel territorial').trim().replace(/\s+/g,' ').slice(0,110);
    }
    function focus(i){
      for(const e of items)e.classList.remove('dx-tour-focus');
      const e=items[i];if(!e||!e.isConnected){stop();return;}
      e.classList.add('dx-tour-focus');name.textContent=title(e);counter.textContent=(i+1)+' / '+items.length;
      e.scrollIntoView({behavior:reduced.matches?'instant':'smooth',block:'center',inline:'nearest'});
    }
    function tick(now){if(!active||paused)return;if(!last)last=now;elapsed+=Math.min(.25,(now-last)/1000);last=now;
      if(elapsed>=seconds){elapsed=0;index=(index+1)%items.length;focus(index)}
      if(active){progress.value=elapsed;raf=requestAnimationFrame(tick)}}
    function playback(){if(!active)return;paused=!paused;pauseButton.textContent=paused?'Continuar':'Pausar';if(paused)cancelAnimationFrame(raf);else{last=0;raf=requestAnimationFrame(tick)}}
    function stop(){
      if(!active)return;active=false;paused=false;cancelAnimationFrame(raf);document.body.classList.remove('dx-tour-playing');
      for(const e of items)e.classList.remove('dx-tour-candidate','dx-tour-focus');items=[];hud.hidden=true;
      for(const x of scrolls){if(x.element.isConnected){x.element.scrollTop=x.top;x.element.scrollLeft=x.left}}scrolls=[];
      if(previousScroll)window.scrollTo({left:previousScroll.x,top:previousScroll.y,behavior:'instant'});
      if(previousFocus&&previousFocus.isConnected)previousFocus.focus({preventScroll:true});
    }
    function begin(){
      if(active)return;items=collect();if(items.length<2){launch.title='No hay suficientes paneles disponibles para el recorrido.';return;}
      previousScroll={x:scrollX,y:scrollY};previousFocus=document.activeElement;scrolls=[];
      const seen=new Set();
      for(const e of items){for(let p=e.parentElement;p&&p!==document.body;p=p.parentElement){if(!seen.has(p)&&(p.scrollHeight>p.clientHeight||p.scrollWidth>p.clientWidth)){seen.add(p);scrolls.push({element:p,top:p.scrollTop,left:p.scrollLeft})}}}
      active=true;paused=false;index=0;elapsed=0;last=0;document.body.classList.add('dx-tour-playing');
      for(const e of items)e.classList.add('dx-tour-candidate');
      hud.hidden=false;pauseButton.textContent='Pausar';progress.value=0;focus(0);raf=requestAnimationFrame(tick);
    }
    const pauseButton=button('Pausar',playback);button('Siguiente',()=>{if(active){elapsed=0;last=0;index=(index+1)%items.length;focus(index);progress.value=0}});
    button('Salir',stop);const progress=document.createElement('progress');progress.id='dx-tour-progress';progress.max=seconds;progress.value=0;progress.setAttribute('aria-label','Avance del panel');
    hud.append(labels,actions,progress);document.body.append(hud);launch.addEventListener('click',begin);
    document.addEventListener('keydown',e=>{if(active&&e.key==='Escape')stop()});
    // Do not keep a background presentation running when the page is hidden.
    document.addEventListener('visibilitychange',()=>{if(document.hidden&&active&&!paused)playback()});
    if(new URLSearchParams(location.search).get('tour')==='1'){
      let attempts=0;const tryStart=()=>{if(collect().length>=2){begin()}else if(++attempts<15)setTimeout(tryStart,600)};setTimeout(tryStart,450);
    }
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',startWhenReady,{once:true});else startWhenReady();
})();

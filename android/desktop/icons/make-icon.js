// The PC's icon, made from the phone's drawing (app/src/main/res/drawable/ic_launcher_*.xml), so the two look the same.
// node make-icon.js OUTDIR (needs playwright), then python3 make-ico.py OUTDIR
const {chromium}=require('playwright'),fs=require('fs');const out=process.argv[2];
// Android shows the middle 72 of the drawing's 108, cut to the phone's shape: here a squircle (a superellipse)
const N=3.4,pts=[];for(let i=0;i<360;i++){const t=i*Math.PI/180,c=Math.cos(t),s=Math.sin(t);
 pts.push((54+36*Math.sign(c)*Math.abs(c)**(2/N)).toFixed(3)+','+(54+36*Math.sign(s)*Math.abs(s)**(2/N)).toFixed(3))}
const note=c=>`<path d="M44,40.5 L74,33.5 L74,68 M44,40.5 L44,73" fill="none" stroke="${c}" stroke-width="7.5" stroke-linecap="round" stroke-linejoin="round"/>
<ellipse cx="36.5" cy="73.5" rx="10" ry="8" transform="rotate(-18 36.5 73.5)" fill="${c}"/><ellipse cx="66.5" cy="68.5" rx="10" ry="8" transform="rotate(-18 66.5 68.5)" fill="${c}"/>`;
const svg=k=>`<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="100%" height="100%"><defs>
<linearGradient id="g" gradientUnits="userSpaceOnUse" x1="0" y1="0" x2="108" y2="108"><stop offset="0" stop-color="#8B5CF6"/><stop offset=".55" stop-color="#6366F1"/><stop offset="1" stop-color="#06B6D4"/></linearGradient>
<radialGradient id="l" gradientUnits="userSpaceOnUse" cx="30" cy="22" r="81"><stop offset="0" stop-color="#fff" stop-opacity=".28"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>
<clipPath id="c"><polygon points="${pts.join(' ')}"/></clipPath></defs>
<g clip-path="url(#c)"><rect width="108" height="108" fill="url(#g)"/><rect width="108" height="108" fill="url(#l)"/>
<g fill="none" stroke="#fff" stroke-opacity=".1" stroke-width="1.6"><circle cx="54" cy="54" r="40"/><circle cx="54" cy="54" r="32"/></g>
<g transform="translate(55.5 53.6) scale(${.64*k}) translate(-54 -54)" opacity=".2">${note('#1E1B4B')}</g>
<g transform="translate(55.5 52) scale(${.64*k}) translate(-54 -54)">${note('#fff')}</g></g></svg>`;
(async()=>{const b=await chromium.launch();const p=await b.newPage();
 for(const s of [16,20,24,32,40,48,64,128,256,512]){const k=s<=24?1.3:s<=48?1.15:1;   // (small: the note a little bigger, to be read)
  await p.setViewportSize({width:s,height:s});await p.setContent(`<body style="margin:0;width:${s}px;height:${s}px">${svg(k)}</body>`);
  await p.screenshot({path:`${out}/${s}.png`,omitBackground:true})}
 fs.writeFileSync(out+'/icon.svg',svg(1));await b.close()})()

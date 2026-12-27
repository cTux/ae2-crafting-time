'use strict';

const $ = id => document.getElementById(id);
const canvas = document.querySelector('canvas');
const ctx = canvas.getContext('2d');
const colors = {Project: '#63efdf', Required: '#ffbf69', Optional: '#94a5ff', Exception: '#f38dbb'};
const ae = 'Applied Energistics 2';
const time = 'Crafting Time';
let nodes, edges, selected, hover, drag;
let yaw, pitch, zoom;

for (const id of targets) {
  const [game, loader] = id.split('-');
  $('target').add(new Option(({forge:'Forge', fabric:'Fabric', neoforge:'NeoForge'})[loader] + ' ' + game, id));
}

function build() {
  const index = $('target').selectedIndex;
  const fabric = targets[index].endsWith('fabric');
  const split = $('mode').selectedIndex === 1;
  nodes = new Map();
  edges = [];
  function add(name, type, version, test) {
    nodes.set(name, {name, type, version, test, color: colors[type]});
  }
  function link(from, to, relation = 'Requires') {
    edges.push({from: nodes.get(from), to: nodes.get(to), relation});
  }
  if (split) {
    for (const [key, name] of Object.entries({
      core:'Core', time, guide:'Guide', monitor:'Issues Monitor', debug:'Debug'
    })) add(name, 'Project', versions[key]);
  } else add(time, 'Project', 'Legacy 1.x');

  for (const [name, required, ...entries] of matrix) {
    if (!entries[index]) continue;
    const [version, test] = entries[index];
    if (split) {
      if ([ae, fabric ? 'Fabric API' : 'GuideME'].includes(name)) add(name, 'Required', version);
    } else {
      const exception = /not pinned|separate|excluded|latest|bundled/i.test(version + ' ' + test);
      add(name, required ? 'Required' : exception ? 'Exception' : 'Optional', version, test);
      link(time, name, required ? 'Requires' : 'Matrix entry');
    }
  }
  if (split) {
    for (const node of nodes.values()) {
      if (node.type !== 'Project') continue;
      link(node.name, ae);
      if (node.name !== 'Core') link(node.name, 'Core');
    }
    if (fabric) {
      for (const mod of ['Guide', 'Issues Monitor', 'Debug']) link(mod, 'Fabric API');
    } else link('Guide', 'GuideME');
  } else {
    if (nodes.has('ExtendedAE-Plus')) link('ExtendedAE-Plus', 'ExtendedAE');
    if (targets[index] === '26.1.2-neoforge') link('AE2 WCWT', 'AE2 Wireless Terminals');
    if (nodes.has('Crazy AE2 Addons')) link('Crazy AE2 Addons', 'AE2 Wireless Terminals');
  }

  // A staggered spiral keeps the front view readable. Depth changes on each turn.
  const count = nodes.size - 1;
  let i = 0;
  for (const n of nodes.values()) {
    const angle = i * 2.4;
    const radius = i ? .2 + .8 * Math.sqrt(i / count) : 0;
    n.x = radius * Math.cos(angle);
    n.y = radius * Math.sin(angle);
    n.z = .57 * Math.sin(i * 1.61);
    i++;
  }
  $('legend').replaceChildren();
  for (const type of new Set(Array.from(nodes.values(), n => n.type))) {
    const label = document.createElement('span');
    label.append(dot(colors[type]), type);
    $('legend').append(label);
  }
  reset();
}

function dot(color) {
  const icon = document.createElement('i');
  icon.style.setProperty('--color', color);
  return icon;
}

function button(node) {
  const b = document.createElement('button');
  b.append(dot(node.color), node.name);
  b.onclick = () => select(node);
  return b;
}

function filterList() {
  const query = $('search').value.toLowerCase().trim();
  for (const b of $('list').children) b.hidden = !b.textContent.toLowerCase().includes(query);
  draw();
}

function select(node) {
  selected = node;
  const panel = $('details');
  function line(tag, value) {
    const el = document.createElement(tag);
    el.textContent = value;
    panel.append(el);
  }
  panel.replaceChildren();
  line('small', node.type + ' · ' + nodes.size + ' nodes');
  line('h2', node.name);
  line('p', (node.type === 'Project' ? 'Build · ' : 'Matrix · ') + node.version);
  if (node.test) line('p', 'Test driver · ' + node.test);
  if (node.type === 'Exception') line('p', 'Check the matrix notes before using this entry in a full client.');
  if (node.name === time && node.version === 'Legacy 1.x') {
    line('p', 'Solid lines show requirements. Dotted lines show integrations. Pink nodes have special setup or pinning notes.');
    line('p', 'Versions are client references, not minimums. Select a node to see its test coverage.');
  }
  for (const [title, key, other] of [['Requires','from','to'], ['Required by','to','from']]) {
    const links = edges.filter(e => e[key] === node && e.relation === 'Requires');
    if (links.length) line('p', title);
    for (const edge of links) panel.append(button(edge[other]));
  }
  if (node.name === 'Issues Monitor') line('p', 'Requires Core ≥1.0.1 and <2. Crafting a new Monitor also needs Guide.');
  if (node.name === 'Core') line('p', 'Issues Monitor needs Core ≥1.0.1. The other addons need ≥1.0.0. All require Core <2.');
  panel.scrollTop = 0;
  for (const b of $('list').children) b.setAttribute('aria-pressed', b.textContent === node.name);
  draw();
}

function reset() {
  yaw = pitch = 0;
  zoom = 1;
  hover = null;
  $('search').value = '';
  $('list').replaceChildren(...Array.from(nodes.values(), button));
  $('list').scrollTop = 0;
  select(nodes.values().next().value);
}

function draw() {
  const w = canvas.clientWidth, h = canvas.clientHeight;
  const unit = Math.min((w - 56) / 2.55, (h - 116) / 2.3) * zoom;
  ctx.clearRect(0, 0, w, h);
  const focus = hover || selected;
  const visible = new Set([focus]);
  for (const n of nodes.values()) {
    const z = n.z * Math.cos(yaw) - n.x * Math.sin(yaw);
    const depth = z * Math.cos(pitch) + n.y * Math.sin(pitch);
    const scale = 4 / (4 - depth);
    n.u = w/2 + unit * (n.x * Math.cos(yaw) + n.z * Math.sin(yaw)) * scale * Math.min(1.42, (w - 56) / (2.55 * unit) * zoom);
    n.v = h/2 + unit * (n.y * Math.cos(pitch) - z * Math.sin(pitch)) * scale;
    n.r = (n.type === 'Project' ? 12 : 7) * scale * Math.sqrt(zoom);
  }
  for (const {from, to, relation} of edges) {
    const active = focus === from || focus === to;
    if (active) { visible.add(from); visible.add(to); }
    ctx.globalAlpha = active ? .68 : .16;
    ctx.strokeStyle = to.color;
    ctx.setLineDash(relation === 'Requires' ? [] : [3, 5]);
    ctx.beginPath();
    ctx.moveTo(from.u, from.v);
    ctx.lineTo(to.u, to.v);
    ctx.stroke();
  }
  ctx.setLineDash([]);
  const ordered = [...nodes.values()].sort((a,b) => a.r - b.r);
  for (const n of ordered) {
    const {u,v,r,color} = n;
    ctx.globalAlpha = visible.has(n) ? 1 : .38;
    const fill = ctx.createRadialGradient(u-r*.35, v-r*.4, 0, u,v,r);
    fill.addColorStop(0,'white');
    fill.addColorStop(.45,color);
    fill.addColorStop(1,color + '88');
    ctx.fillStyle = fill;
    ctx.shadowColor = color;
    ctx.shadowBlur = 15;
    ctx.beginPath();
    ctx.arc(u,v,r,0,Math.PI*2);
    ctx.fill();
    ctx.shadowBlur = 0;
    if (n === focus) {
      ctx.strokeStyle = color;
      ctx.beginPath();
      ctx.arc(u,v,r+5,0,Math.PI*2);
      ctx.stroke();
    }
  }
  // Reserve label space for the focused node first, even when viewing edge-on.
  const boxes = [];
  ctx.textAlign = 'center';
  ctx.lineJoin = 'round';
  const query = $('search').value.toLowerCase().trim();
  for (const n of [focus, ...ordered.reverse()]) {
    if (n !== focus && query && !n.name.toLowerCase().includes(query)) continue;
    ctx.font = n === focus ? 'bold 14px system-ui' : '12px system-ui';
    const half = ctx.measureText(n.name).width/2 + 5;
    const x = Math.max(half, Math.min(w-half, n.u));
    const y = n.v + n.r + 20;
    if (y < 45 || y > h-58 || n.u < 0 || n.u > w ||
        boxes.some(b => Math.abs(b.y-y)<18 && Math.abs(b.x-x)<half+b.half)) continue;
    boxes.push({x,y,half});
    ctx.globalAlpha = visible.has(n) || query ? 1 : .55;
    ctx.strokeStyle = '#0b1120';
    ctx.lineWidth = 4;
    ctx.strokeText(n.name,x,y);
    ctx.lineWidth = 1;
    ctx.fillStyle = n === focus ? n.color : '#e3eaff';
    ctx.fillText(n.name,x,y);
  }
  ctx.globalAlpha = 1;
}

function hit(e) {
  return [...nodes.values()].find(n => Math.hypot(n.u-e.offsetX, n.v-e.offsetY) < n.r+7);
}
canvas.onpointerdown = e => {
  canvas.setPointerCapture(e.pointerId);
  drag = {x:e.clientX, y:e.clientY, yaw, pitch};
};
canvas.onpointermove = e => {
  if (drag) {
    yaw = drag.yaw + (e.clientX-drag.x)*.008;
    pitch = drag.pitch - (e.clientY-drag.y)*.008;
    hover = null;
  } else hover = hit(e);
  canvas.style.cursor = drag ? 'grabbing' : hover ? 'pointer' : 'grab';
  draw();
};
canvas.onpointerup = e => {
  if (drag && Math.hypot(e.clientX-drag.x,e.clientY-drag.y)<5) select(hit(e) || selected);
  drag = null;
};
canvas.onpointercancel = () => { drag = null; };
canvas.onpointerleave = () => { hover = null; draw(); };
function magnify(factor) {
  zoom = Math.max(.45, Math.min(4, zoom * factor));
  draw();
}
canvas.onwheel = e => { e.preventDefault(); magnify(Math.exp(-e.deltaY*.001)); };
$('minus').onclick = () => magnify(.8);
$('plus').onclick = () => magnify(1.25);
$('reset').onclick = reset;
$('search').oninput = filterList;
$('target').onchange = $('mode').onchange = build;
build();
new ResizeObserver(() => {
  canvas.width = canvas.clientWidth * devicePixelRatio;
  canvas.height = canvas.clientHeight * devicePixelRatio;
  ctx.scale(devicePixelRatio, devicePixelRatio);
  draw();
}).observe(canvas);

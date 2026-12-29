// Semua angka penting game ada di sini.
export const WEAPONS = {
  pistol:  {name:'Pistol',  dmg:18, rate:.28, mag:12, reload:1.1, spread:.012, range:80,  pellets:1, auto:false, len:.35, sfx:520},
  smg:     {name:'SMG',     dmg:14, rate:.085,mag:30, reload:1.6, spread:.028, range:60,  pellets:1, auto:true,  len:.55, sfx:700},
  ar:      {name:'AR-GOD',  dmg:21, rate:.12, mag:30, reload:1.9, spread:.016, range:130, pellets:1, auto:true,  len:.8,  sfx:380},
  shotgun: {name:'Shotgun', dmg:12, rate:.85, mag:6,  reload:2.3, spread:.075, range:28,  pellets:8, auto:false, len:.75, sfx:200},
  sniper:  {name:'Sniper',  dmg:85, rate:1.3, mag:5,  reload:2.7, spread:.002, range:300, pellets:1, auto:false, len:1.1, sfx:150},
};

export const MODES = {
  tdm: {name:'4 VS 4', size:44, players:8,  target:25, time:300},
  br:  {name:'BATTLE ROYALE', size:100, players:16, time:420},
};

export const RANKS = ['Bronze','Silver','Gold','Platinum','Diamond','Master','GodFire'];
export const rankIndex = rp => Math.min(RANKS.length - 1, Math.floor(rp / 100));
export const rankLabel = rp => rankIndex(rp) === RANKS.length - 1 ? `GodFire ${rp - 600} RP` : `${RANKS[rankIndex(rp)]} ${rp % 100}/100`;

export const SPIN_COST = 100, DUP_REFUND = 30;
export const RARITY = {
  Biasa:   {w:60, color:'#9aa4b2'},
  Langka:  {w:28, color:'#3fa9ff'},
  Epik:    {w:10, color:'#c061ff'},
  Legenda: {w:2,  color:'#ffb000'},
};
const S = (id, kind, name, rarity, color, glow) => ({id, kind, name, rarity, color, glow});
export const SKINS = [
  S('g_green','gun','Senjata Hutan','Biasa',0x3f7d3a), S('g_sand','gun','Senjata Gurun','Biasa',0xc2a366), S('g_white','gun','Senjata Salju','Biasa',0xe8eef5),
  S('g_blue','gun','Senjata Samudra','Langka',0x1e6fd9,0x0a2a66), S('g_red','gun','Senjata Bara','Langka',0xc62828,0x4a0000),
  S('g_neon','gun','Senjata Neon','Epik',0x12f7c0,0x0a8f70), S('g_violet','gun','Senjata Void','Epik',0x8e24ff,0x3b0a80),
  S('g_god','gun','GODFIRE Emas','Legenda',0xffc107,0xb35c00),
  S('c_black','char','Seragam Bayangan','Biasa',0x20242c), S('c_orange','char','Seragam Jingga','Biasa',0xe67e22),
  S('c_pink','char','Seragam Sakura','Langka',0xff6fa5), S('c_cyan','char','Seragam Es','Epik',0x40e0ff,0x0a6a80),
  S('c_gold','char','Armor Dewa Api','Legenda',0xffc107,0x8a3b00),
  S('x_red','cross','Crosshair Merah','Biasa',0xff3b3b), S('x_cyan','cross','Crosshair Cyan','Langka',0x00e5ff), S('x_gold','cross','Crosshair Emas','Epik',0xffd54a),
];
export const skinById = id => SKINS.find(s => s.id === id);

export const BOT_NAMES = ['Rambo','Joko','Ucup','Naga','Elang','Macan','Kancil','Bagas','Raka','Dewa','Sinta','Bima','Gatot','Arjuna','Srikandi','Petir','Komodo','Garuda','Badak','Hiu'];

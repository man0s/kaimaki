// Writes the Android string resources from src/i18n, so both apps say the same.
// Run it after changing a text: node tools/android-strings.mjs
// Functions become format strings or plurals, and every one is compared with the original before anything is written.
import { mkdirSync, writeFileSync } from 'node:fs';

const LANGS = ['en', 'el', 'de', 'es', 'fr', 'it', 'nl', 'pt', 'sv', 'pl', 'ro', 'tr', 'uk', 'ru', 'ar', 'id', 'vi', 'zh', 'ja', 'ko'];
const FOLDER = { en: 'values', id: 'values-in' };
const RES = new URL('../android/app/src/main/res/', import.meta.url);

/** Only for the web */
const SKIP = new Set(['update', 'setup.app', 'setup.install', 'setup.installIos', 'nav.main', 'scenes.freddo', 'scenes.greek', 'freddo.full', 'freddo.ice', 'freddo.shotDone', 'review.label', 'share.link', 'share.copied', 'freddo.steps.enjoy.title']);

/** What the web calls the browser is a phone here: [browser, phone], then the texts about storage. */
const PHONE = {
  en: [['in this browser', 'on this phone'], 'Your journal lives on this phone. Save a backup before you delete the app or change phones.', 'Nothing is being saved right now. Your phone may be out of space.'],
  el: [['σε αυτόν τον browser', 'σε αυτό το κινητό'], 'Το ημερολόγιό σου μένει σε αυτό το κινητό. Κράτα αντίγραφο πριν σβήσεις την εφαρμογή ή αλλάξεις κινητό.', 'Αυτή τη στιγμή δεν αποθηκεύεται τίποτα. Ίσως γέμισε ο χώρος του κινητού.'],
  de: [['in diesem Browser', 'auf diesem Handy'], 'Dein Tagebuch liegt auf diesem Handy. Sichere es, bevor du die App löschst oder das Handy wechselst.', 'Gerade wird nichts gespeichert. Vielleicht ist der Speicher voll.'],
  es: [['en este navegador', 'en este teléfono'], 'Tu diario está en este teléfono. Guarda una copia antes de borrar la app o cambiar de teléfono.', 'Ahora no se está guardando nada. Puede que no quede espacio en el teléfono.'],
  fr: [['dans ce navigateur', 'sur ce téléphone'], 'Ton journal est sur ce téléphone. Fais une sauvegarde avant de supprimer l’app ou de changer de téléphone.', 'Rien n’est enregistré pour le moment. Le téléphone manque peut-être d’espace.'],
  it: [['in questo browser', 'su questo telefono'], 'Il tuo diario è su questo telefono. Salva una copia prima di eliminare l’app o cambiare telefono.', 'Ora non viene salvato nulla. Forse lo spazio sul telefono è finito.'],
  nl: [['in deze browser', 'op deze telefoon'], 'Je logboek staat op deze telefoon. Maak een back-up voordat je de app verwijdert of van telefoon wisselt.', 'Er wordt nu niets bewaard. Misschien is de opslag vol.'],
  pt: [['neste navegador', 'neste telemóvel'], 'O teu diário está neste telemóvel. Guarda uma cópia antes de apagar a app ou mudar de telemóvel.', 'Nada está a ser guardado agora. O telemóvel pode estar sem espaço.'],
  sv: [['i den här webbläsaren', 'i den här telefonen'], 'Din dagbok finns i den här telefonen. Spara en kopia innan du tar bort appen eller byter telefon.', 'Inget sparas just nu. Telefonens lagring kan vara full.'],
  pl: [['w tej przeglądarce', 'w tym telefonie'], 'Twój dziennik jest w tym telefonie. Zapisz kopię, zanim usuniesz aplikację lub zmienisz telefon.', 'Nic się teraz nie zapisuje. Być może brakuje miejsca w telefonie.'],
  ro: [['în acest browser', 'pe acest telefon'], 'Jurnalul tău este pe acest telefon. Salvează o copie înainte să ștergi aplicația sau să schimbi telefonul.', 'Acum nu se salvează nimic. Poate că telefonul nu mai are spațiu.'],
  tr: [['bu tarayıcıda', 'bu telefonda'], 'Günlüğün bu telefonda. Uygulamayı silmeden ya da telefon değiştirmeden önce yedek al.', 'Şu anda hiçbir şey kaydedilmiyor. Telefonda yer kalmamış olabilir.'],
  uk: [['в цьому браузері', 'на цьому телефоні'], 'Твій щоденник на цьому телефоні. Збережи копію, перш ніж видаляти застосунок чи міняти телефон.', 'Зараз нічого не зберігається. Можливо, на телефоні бракує місця.'],
  ru: [['в этом браузере', 'на этом телефоне'], 'Твой дневник на этом телефоне. Сохрани копию, прежде чем удалять приложение или менять телефон.', 'Сейчас ничего не сохраняется. Возможно, на телефоне нет места.'],
  ar: [['في هذا المتصفح', 'على هذا الهاتف'], 'سجلك محفوظ على هذا الهاتف. احفظ نسخة قبل حذف التطبيق أو تغيير الهاتف.', 'لا يُحفظ شيء الآن. ربما امتلأت مساحة الهاتف.'],
  id: [['di browser ini', 'di ponsel ini'], 'Jurnalmu ada di ponsel ini. Simpan cadangan sebelum menghapus aplikasi atau ganti ponsel.', 'Saat ini tidak ada yang tersimpan. Mungkin ruang ponsel penuh.'],
  vi: [['trong trình duyệt này', 'trên điện thoại này'], 'Nhật ký của bạn nằm trên điện thoại này. Hãy lưu bản sao trước khi xóa ứng dụng hoặc đổi điện thoại.', 'Hiện không lưu được gì. Có thể điện thoại đã hết dung lượng.'],
  zh: [['这个浏览器里', '这部手机里'], '你的记录保存在这部手机里。删除应用或换手机之前，请先备份。', '现在无法保存任何内容。手机空间可能不足。'],
  ja: [['このブラウザ', 'このスマホ'], '記録はこのスマホに保存されます。アプリの削除や機種変更の前にバックアップしてください。', '今は何も保存されていません。空き容量が足りないかもしれません。'],
  ko: [['이 브라우저', '이 휴대폰'], '기록은 이 휴대폰에 저장돼요. 앱을 지우거나 휴대폰을 바꾸기 전에 백업하세요.', '지금은 아무것도 저장되지 않아요. 휴대폰 공간이 부족할 수 있어요.'],
};

const key = (path) => path.join('_').replace(/([a-z])([A-Z])/g, '$1_$2').toLowerCase();
const escape = (text) => text.replace(/\\/g, '\\\\').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/'/g, "\\'").replace(/"/g, '\\"').replace(/^([@?])/, '\\$1').replace(/\n/g, '\\n');
const fill = (template, args) => template.replace(/%(\d)\$s|%%/g, (all, i) => (i ? String(args[i - 1]) : '%'));

const MARKS = [7919, 7927, 7937, 7949];
function toTemplate(text, marks) {
  let out = text.replace(/%/g, '%%');
  marks.forEach((mark, i) => (out = out.replaceAll(String(mark), `%${i + 1}$s`)));
  return out;
}
const SAMPLES = [...Array(131).keys()];

function plain(fn) {
  const template = toTemplate(fn(...MARKS.slice(0, fn.length)), MARKS.slice(0, fn.length));
  if (fn(...Array(fn.length).fill(1)) !== fill(template, Array(fn.length).fill(1))) return null;
  for (let i = 0; i < fn.length; i++)
    for (const n of SAMPLES) {
      const args = MARKS.slice(0, fn.length).with(i, n);
      if (fn(...args) !== fill(template, args)) return null;
    }
  return template;
}
/** Plural forms that depend on argument `at` */
function forms(lang, fn, at) {
  const rules = new Intl.PluralRules(lang);
  const out = {};
  for (const n of SAMPLES.toReversed()) {
    const form = rules.select(n);
    if (out[form]) continue;
    const args = MARKS.slice(0, fn.length).with(at, n);
    const text = fn(...args);
    // "1 bean and 1 shot": the one that counts comes last. The check below notices when it does not.
    let template = text.replace(/%/g, '%%').replace(new RegExp(`(?<!\\d)${n}(?!\\d)(?!.*(?<!\\d)${n}(?!\\d))`), `%${at + 1}$s`);
    args.forEach((mark, i) => i !== at && (template = template.replaceAll(String(mark), `%${i + 1}$s`)));
    out[form] = template;
  }
  for (const n of SAMPLES.slice(1))
    for (const other of fn.length > 1 ? [2, 5, 21, 100, 7919] : [0]) {
      const args = Array(fn.length).fill(other).with(at, n);
      if (fill(out[rules.select(n)] ?? out.other, args) !== fn(...args)) return null;
    }
  out.other ??= Object.values(out).at(-1);
  return out;
}

function flatten(messages, found, path = []) {
  const visit = (here, text) => SKIP.has(here.join('.')) || found(here, text);
  for (const [name, value] of Object.entries(messages)) {
    const here = [...path, name];
    if (Array.isArray(value) && path.at(-1) === 'steps') value.forEach((text, i) => visit([...here, ['title', 'text'][i]], text));
    else if (Array.isArray(value) && value.length === 2) value.forEach((text, i) => visit([...here, ['title', 'text'][i]], text));
    else if (Array.isArray(value)) value.forEach((text, i) => visit([...here, String(i + 1)], text));
    else if (typeof value === 'object') SKIP.has(here.join('.')) || flatten(value, found, here);
    else visit(here, value);
  }
}

const all = {};
for (const lang of LANGS) {
  const messages = (await import(`../src/i18n/${lang}.ts`))[lang];
  const [[browser, phone], local, notStored] = PHONE[lang];
  const { remind } = messages.backup;
  if (!remind(21).includes(browser)) throw new Error(`${lang}: "${browser}" is no longer in backup.remind`);
  const words = (all[lang] = new Map());
  flatten({
    ...messages,
    notStored,
    backup: { ...messages.backup, remind: (n) => remind(n).replace(browser, phone) },
    setup: {
      ...messages.setup, local,
      imported: (beans, shots) => messages.setup.imported(beans, shots),
      importedOne: (shots) => messages.setup.imported(1, shots),
    },
    share: { ...messages.share, recipe: (dose, out) => messages.share.recipe(dose, out, null), recipeTime: (dose, out, time) => messages.share.recipe(dose, out, time || 1) },
    spoonsNone: messages.spoons(0), spoonsHalf: messages.spoons(0.5), spoons: (n) => (n ? messages.spoons(n) : messages.spoons(100)),
    freddo: { ...messages.freddo, steps: { ...messages.freddo.steps, milk: [messages.freddo.steps.milk[0], (ml) => messages.freddo.steps.milk[1].replace('{milk}', ml)] } },
  }, (path, value) => words.set(key(path), value));
}

// A text is a plural when it has to be one in any language, and then in all of them, on the same number.
const kinds = new Map();
const skipZero = new Set(['share_recipe_time', 'spoons']);
for (const [name, value] of all.en) {
  if (typeof value === 'string') { kinds.set(name, 'text'); continue; }
  const fits = (test) => LANGS.every((lang) => test(lang, all[lang].get(name)));
  const wrap = (fn) => skipZero.has(name) ? Object.defineProperty((...a) => fn(...a.map((n) => n || 100)), 'length', { value: fn.length }) : fn;
  if (name === 'share_recipe_time' || fits((_, fn) => plain(wrap(fn)) !== null)) { kinds.set(name, 'format'); continue; }
  const at = [...Array(value.length).keys()].find((i) => fits((lang, fn) => forms(lang, fn, i)));
  if (at === undefined) throw new Error(`${name} fits neither a format nor one plural: ${LANGS.filter((l) => !plain(all[l].get(name)) && !forms(l, all[l].get(name), value.length - 1))}`);
  kinds.set(name, at);
}

for (const lang of LANGS) {
  const lines = [];
  for (const [name, kind] of kinds) {
    const value = all[lang].get(name);
    if (value === undefined) throw new Error(`${lang} has no ${name}`);
    if (kind === 'text') lines.push(`    <string name="${name}"${value.includes('%') ? ' formatted="false"' : ''}>${escape(value)}</string>`);
    else if (kind === 'format') lines.push(`    <string name="${name}">${escape(toTemplate(value(...MARKS.slice(0, value.length)), MARKS.slice(0, value.length)))}</string>`);
    else {
      const order = ['zero', 'one', 'two', 'few', 'many', 'other'];
      const items = Object.entries(forms(lang, value, kind)).sort(([a], [b]) => order.indexOf(a) - order.indexOf(b));
      lines.push(`    <plurals name="${name}">`, ...items.map(([form, text]) => `        <item quantity="${form}">${escape(text)}</item>`), '    </plurals>');
    }
  }
  if (all[lang].size !== all.en.size) throw new Error(`${lang} has texts that English does not have`);
  const dir = new URL(`${FOLDER[lang] ?? `values-${lang}`}/`, RES);
  mkdirSync(dir, { recursive: true });
  writeFileSync(new URL('strings.xml', dir), `<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated from src/i18n/${lang}.ts by tools/android-strings.mjs. Do not edit. -->\n<resources>\n${lines.join('\n')}\n</resources>\n`);
}
console.log(`${LANGS.length} languages, ${kinds.size} texts. Plurals: ${[...kinds].filter(([, k]) => typeof k === 'number').map(([n, k]) => `${n}(${k + 1})`).join(', ')}`);

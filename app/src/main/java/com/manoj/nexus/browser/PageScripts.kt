package com.manoj.nexus.browser

/** JavaScript the browser runs inside pages. Kept read-only except for the reading styles, which the person turns on. */
object PageScripts {

    /** Reads the page into a small JSON object. It never changes the page. */
    val EXTRACT = """
(function() {
  try {
    function meta(sel, attr) { var e = document.querySelector(sel); return e ? (e.getAttribute(attr || 'content') || e.textContent || '').trim() : ''; }
    var root = document.querySelector('article') || document.querySelector('main') || document.querySelector('[role=main]') || document.body;
    if (!root) return JSON.stringify({});
    var blocks = root.querySelectorAll('h1,h2,h3,h4,p,li,blockquote,pre,td,figcaption,dd');
    var out = []; var seen = 0;
    for (var i = 0; i < blocks.length && seen < 60000; i++) {
      var b = blocks[i];
      if (b.closest('nav,footer,aside,[aria-hidden=true],script,style,noscript')) continue;
      var t = (b.innerText || '').replace(/\s+/g, ' ').trim();
      if (t.length < 2) continue;
      out.push(t); seen += t.length;
    }
    if (out.length < 3) { out = [(document.body.innerText || '').slice(0, 60000)]; }
    var heads = []; var hs = root.querySelectorAll('h1,h2,h3');
    for (var j = 0; j < hs.length && heads.length < 40; j++) { var ht = (hs[j].innerText || '').trim(); if (ht) heads.push(ht.slice(0, 160)); }
    var host = location.hostname.replace(/^www\./, '');
    var links = document.querySelectorAll('a[href^="http"]'); var outbound = 0; var cites = 0;
    for (var k = 0; k < links.length; k++) {
      var h = ''; try { h = new URL(links[k].href).hostname.replace(/^www\./, ''); } catch (e) {}
      if (h && h !== host) { outbound++; if (links[k].closest('p,li,blockquote,sup,cite')) cites++; }
    }
    var imgs = document.images; var noAlt = 0; var big = [];
    for (var m = 0; m < imgs.length; m++) {
      var im = imgs[m];
      if (!im.hasAttribute('alt')) noAlt++;
      if (im.naturalWidth >= 200 && im.currentSrc && im.currentSrc.indexOf('http') === 0 && big.length < 12) big.push(im.currentSrc);
    }
    var price = meta('meta[property="product:price:amount"]') || meta('meta[property="og:price:amount"]') || meta('[itemprop=price]', 'content') || meta('[itemprop=price]', 'textContent');
    var currency = meta('meta[property="product:price:currency"]') || meta('[itemprop=priceCurrency]', 'content');
    return JSON.stringify({
      title: document.title || '',
      text: out.join('\n'),
      headings: heads,
      author: meta('meta[name=author]') || meta('[rel=author]', 'textContent') || meta('[itemprop=author]', 'textContent'),
      published: meta('meta[property="article:published_time"]') || meta('time[datetime]', 'datetime') || meta('meta[name=date]'),
      description: meta('meta[name=description]') || meta('meta[property="og:description"]'),
      outbound: outbound, citations: cites, noAlt: noAlt, images: big,
      price: (price || '').replace(/[^0-9.,]/g, ''), currency: currency || '',
      lang: document.documentElement.lang || ''
    });
  } catch (e) { return JSON.stringify({ title: document.title || '', text: '' }); }
})();
""".trimIndent()

    val SELECTION = "(function(){ return (window.getSelection && window.getSelection().toString()) || ''; })();"

    /**
     * Reading adjustments applied inside the page (Accessibility Companion).
     * dyslexia: wider letter and word spacing, taller lines, no italics, left aligned.
     * contrast: black text on white (or white on black), underlined links.
     * declutter: hides sidebars, sticky bars and pop-ups to reduce cognitive load.
     */
    fun readingStyle(dyslexia: Boolean, contrast: Boolean, dark: Boolean, declutter: Boolean): String {
        val css = buildString {
            if (dyslexia) append(
                "body, p, li, td, span, a, div { font-family: Verdana, 'Atkinson Hyperlegible', Arial, sans-serif !important; " +
                    "letter-spacing: 0.05em !important; word-spacing: 0.16em !important; line-height: 1.8 !important; " +
                    "font-style: normal !important; text-align: left !important; } p { max-width: 70ch; }",
            )
            if (contrast) {
                val fg = if (dark) "#FFFFFF" else "#000000"; val bg = if (dark) "#000000" else "#FFFFFF"
                append(" html, body, body * { color: $fg !important; background-color: $bg !important; border-color: $fg !important; } a, a * { text-decoration: underline !important; }")
            }
            if (declutter) append(
                " aside, [role=complementary], [class*=sidebar], [class*=popup], [class*=modal], [class*=newsletter], " +
                    "[class*=cookie], [id*=cookie], iframe[src*=ads], [class*=advert], [id*=advert] { display: none !important; } " +
                    "* { animation: none !important; transition: none !important; }",
            )
        }
        val escaped = css.replace("\\", "\\\\").replace("'", "\\'")
        return """
(function(){
  var id = 'nexus-reading-style'; var s = document.getElementById(id);
  if (!s) { s = document.createElement('style'); s.id = id; (document.head || document.documentElement).appendChild(s); }
  s.textContent = '$escaped';
})();
""".trimIndent()
    }

    /**
     * 14. Lists the page's form fields, one per line: id, label, type, required (1/0), options (a|b), current value.
     * Values of password and other sensitive fields are never read.
     */
    val FORM_FIELDS = """
(function() {
  try {
    var out = []; var els = document.querySelectorAll('input,select,textarea');
    for (var i = 0; i < els.length && out.length < 120; i++) {
      var e = els[i]; var type = (e.tagName === 'INPUT' ? (e.type || 'text') : e.tagName.toLowerCase());
      if (['hidden','submit','button','reset','image'].indexOf(type) >= 0) continue;
      var r = e.getBoundingClientRect(); if (r.width === 0 && r.height === 0) continue;
      var id = e.id || e.name || ('nexus-field-' + i); if (!e.id && !e.name) e.setAttribute('data-nexus-id', id);
      var label = '';
      if (e.id) { var l = document.querySelector('label[for="' + e.id.replace(/"/g, '') + '"]'); if (l) label = l.innerText; }
      if (!label && e.closest('label')) label = e.closest('label').innerText;
      if (!label) label = e.getAttribute('aria-label') || e.placeholder || e.name || '';
      var opts = [];
      if (e.tagName === 'SELECT') { for (var j = 0; j < e.options.length && j < 12; j++) opts.push(e.options[j].text.trim()); }
      var sensitive = type === 'password' || /pass|otp|cvv|cvc|card|pin|aadhaar|pan|ssn|captcha/i.test(id + ' ' + label);
      var val = sensitive ? '' : (type === 'checkbox' || type === 'radio' ? (e.checked ? 'yes' : '') : (e.value || ''));
      out.push([id, label.replace(/\s+/g, ' ').trim().slice(0, 120), type, (e.required || e.getAttribute('aria-required') === 'true') ? '1' : '0', opts.join('|'), val.slice(0, 200)].join('\t'));
    }
    return out.join('\n');
  } catch (err) { return ''; }
})();
""".trimIndent()

    /** Puts one value into one field and fires the page's input events. It never submits the form. */
    fun fillField(id: String, value: String): String {
        val q = org.json.JSONObject.quote(id); val v = org.json.JSONObject.quote(value)
        return """
(function() {
  var id = $q; var v = $v;
  var e = document.getElementById(id) || document.querySelector('[name="' + id.replace(/"/g, '') + '"]') || document.querySelector('[data-nexus-id="' + id.replace(/"/g, '') + '"]');
  if (!e || e.type === 'password') return 'missing';
  e.scrollIntoView({block: 'center'}); e.focus();
  if (e.tagName === 'SELECT') { for (var i = 0; i < e.options.length; i++) { if (e.options[i].text.trim() === v) e.selectedIndex = i; } }
  else if (e.type === 'checkbox' || e.type === 'radio') { e.checked = (v === 'yes'); }
  else { var setter = Object.getOwnPropertyDescriptor(Object.getPrototypeOf(e), 'value').set; setter.call(e, v); }
  e.dispatchEvent(new Event('input', {bubbles: true})); e.dispatchEvent(new Event('change', {bubbles: true}));
  return 'ok';
})();
""".trimIndent()
    }

    /** Scrolls to a field and outlines it, so the person can see which one the guide is talking about. */
    fun highlightField(id: String): String {
        val q = org.json.JSONObject.quote(id)
        return """
(function() {
  var id = $q;
  var e = document.getElementById(id) || document.querySelector('[name="' + id.replace(/"/g, '') + '"]') || document.querySelector('[data-nexus-id="' + id.replace(/"/g, '') + '"]');
  if (!e) return 'missing';
  e.scrollIntoView({block: 'center'}); e.style.outline = '3px solid #00A3C4'; e.style.outlineOffset = '2px';
  setTimeout(function(){ e.style.outline = ''; }, 2500);
  return 'ok';
})();
""".trimIndent()
    }
}

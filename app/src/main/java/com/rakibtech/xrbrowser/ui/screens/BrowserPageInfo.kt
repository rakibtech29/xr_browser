package com.rakibtech.xrbrowser.ui.screens

/**
 * Collects layout facts about the current page (viewport, screen, scroll containers and the
 * position of consent-style buttons) as a JSON string, for diagnosing pages that render with
 * unreachable controls. Read-only: it changes nothing on the page.
 */
internal const val PAGE_INFO_JS = """
(function() {
  try {
    var d = document, de = d.documentElement, b = d.body;
    var rect = function(e) { var q = e.getBoundingClientRect(); return [Math.round(q.left), Math.round(q.top), Math.round(q.width), Math.round(q.height)].join(','); };
    var label = function(e) { return ((e.innerText || e.value || e.getAttribute('aria-label') || '') + '').replace(/\s+/g, ' ').trim().slice(0, 32); };
    var describe = function(e) {
      var chain = [], p = e, depth = 0;
      while (p && p !== d && depth < 40) {
        var cs = getComputedStyle(p);
        var notable = p === e || cs.position !== 'static' || /(auto|scroll|hidden)/.test(cs.overflowY) || p.getAttribute('role');
        if (notable && chain.length < 14) {
          chain.push(p.tagName.toLowerCase() + (p.getAttribute('role') ? '[' + p.getAttribute('role') + ']' : '') +
            ' pos=' + cs.position + ' ovf=' + cs.overflowY + ' box=' + rect(p) + ' sh=' + p.scrollHeight + ' st=' + Math.round(p.scrollTop) +
            (cs.touchAction !== 'auto' ? ' ta=' + cs.touchAction : ''));
        }
        p = p.parentElement; depth++;
      }
      return { text: label(e), chain: chain };
    };
    var candidates = [].slice.call(d.querySelectorAll('button,[role=button],a,input[type=submit],[data-cookiebanner]'));
    var consent = candidates.filter(function(e) { return /allow|accept|decline|cookie|continue|agree/i.test(label(e)); }).slice(0, 6).map(describe);
    var lowest = candidates.filter(function(e) { return label(e); }).sort(function(a, c) { return c.getBoundingClientRect().bottom - a.getBoundingClientRect().bottom; }).slice(0, 3).map(describe);
    var vv = window.visualViewport;
    var meta = d.querySelector('meta[name=viewport]');
    var hs = getComputedStyle(de), bs = b ? getComputedStyle(b) : null;
    return JSON.stringify({
      page: location.host + location.pathname,
      ua: navigator.userAgent,
      inner: innerWidth + 'x' + innerHeight,
      outer: outerWidth + 'x' + outerHeight,
      screen: screen.width + 'x' + screen.height + ' avail=' + screen.availWidth + 'x' + screen.availHeight,
      dpr: devicePixelRatio,
      visualViewport: vv ? Math.round(vv.width) + 'x' + Math.round(vv.height) + ' scale=' + vv.scale + ' top=' + Math.round(vv.offsetTop) : null,
      viewportMeta: meta ? meta.content : null,
      doc: 'client=' + de.clientWidth + 'x' + de.clientHeight + ' scroll=' + de.scrollWidth + 'x' + de.scrollHeight + ' scrollY=' + Math.round(window.scrollY),
      html: 'h=' + hs.height + ' ovf=' + hs.overflowY + ' pos=' + hs.position,
      body: bs ? 'h=' + bs.height + ' ovf=' + bs.overflowY + ' pos=' + bs.position + ' ta=' + bs.touchAction + ' sh=' + b.scrollHeight : null,
      dialogs: [].slice.call(d.querySelectorAll('[role=dialog],[aria-modal=true]')).slice(0, 4).map(function(e) { return rect(e) + ' sh=' + e.scrollHeight; }),
      consentButtons: consent,
      lowestButtons: lowest
    });
  } catch (err) {
    return JSON.stringify({ error: String(err) });
  }
})();
"""

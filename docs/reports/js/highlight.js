/*
 * A small syntax highlighter for the report's code panels: Java, bash, YAML
 * and properties-style text. Reads each <code data-lang> block's text, tokenizes
 * it, and writes it back as escaped spans (tok-k keyword or YAML key, tok-s string,
 * tok-c comment, tok-a annotation, tok-t type, tok-n number, tok-f call,
 * tok-v variable, tok-o flag). No dependencies; the page reads fine without it.
 */
(function () {
  'use strict';

  var JAVA_KEYWORDS = ('abstract assert boolean break byte case catch char class const continue default do double ' +
    'else enum extends final finally float for if implements import instanceof int interface long native new ' +
    'package private protected public record return short static super switch synchronized this throw throws ' +
    'try var void volatile while true false null').split(' ');

  var RULES = {
    java: [
      ['c', /\/\/[^\n]*|\/\*[\s\S]*?\*\//y],
      ['s', /"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])'/y],
      ['a', /@[A-Za-z_]\w*/y],
      ['n', /\b\d+(?:\.\d+)?[dDfFlL]?\b/y],
      ['w', /[A-Za-z_]\w*/y]
    ],
    bash: [
      ['c', /#[^\n]*/y],
      ['s', /"(?:\\.|[^"\\])*"|'[^']*'/y],
      ['v', /\$\{[^}]*\}|\$[A-Za-z_]\w*|\b[A-Z_][A-Z0-9_]*(?==)/y],
      ['o', /(?:^|(?<=\s))--?[A-Za-z][\w.=-]*/y],
      ['w', /[A-Za-z_][\w.-]*/y]
    ],
    yaml: [
      ['c', /#[^\n]*/y],
      ['s', /"(?:\\.|[^"\\\n])*"|'[^'\n]*'/y],
      ['v', /\$\{[^}\n]*\}/y],
      ['k', /[A-Za-z_][\w.-]*(?=[ \t]*:(?:[ \t]|\n|$))/y],
      ['n', /\b\d+(?:\.\d+)?[a-z]?\b/y],
      ['w', /[A-Za-z_][\w.-]*/y]
    ],
    text: [
      ['c', /#[^\n]*/y],
      ['n', /\b\d+(?:\.\d+)?\b/y]
    ]
  };

  function escape(s) {
    return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  }

  function span(kind, text) {
    return '<span class="tok-' + kind + '">' + escape(text) + '</span>';
  }

  function word(lang, text, source, end, lineStart) {
    if (lang === 'java') {
      if (JAVA_KEYWORDS.indexOf(text) >= 0) return span('k', text);
      if (/^[A-Z]/.test(text)) return span('t', text);
      if (/^\s*\(/.test(source.slice(end, end + 3))) return span('f', text);
      return escape(text);
    }
    if (lang === 'bash' && lineStart) return span('f', text);
    return escape(text);
  }

  function highlight(source, lang) {
    var rules = RULES[lang] || RULES.text;
    var out = '';
    var i = 0;
    var lineStart = true;
    while (i < source.length) {
      var matched = false;
      for (var r = 0; r < rules.length; r++) {
        var re = rules[r][1];
        re.lastIndex = i;
        var m = re.exec(source);
        if (m && m[0].length > 0) {
          var text = m[0];
          var kind = rules[r][0];
          out += kind === 'w' ? word(lang, text, source, i + text.length, lineStart) : span(kind, text);
          if (kind !== 'v' || text.charAt(0) === '$') lineStart = false;
          i += text.length;
          matched = true;
          break;
        }
      }
      if (!matched) {
        var ch = source.charAt(i);
        if (ch === '\n' || ch === '|' || ch === ';' || ch === '(' || ch === '&') lineStart = true;
        else if (!/\s/.test(ch) && ch !== '=') lineStart = false;
        out += escape(ch);
        i++;
      }
    }
    return out;
  }

  document.querySelectorAll('code[data-lang]').forEach(function (el) {
    el.innerHTML = highlight(el.textContent, el.getAttribute('data-lang'));
  });
})();

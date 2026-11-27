/* Leitor de preços: extrai nome, preço e imagem do HTML de uma página de produto.
   Ordem: JSON-LD (schema.org) -> meta tags -> regras específicas de algumas lojas. */
var Scraper = (function () {
  var LOJAS = {
    mercadolivre: "Mercado Livre", mercadolibre: "Mercado Livre", amazon: "Amazon", kabum: "KaBuM!",
    magazineluiza: "Magalu", magalu: "Magalu", americanas: "Americanas", casasbahia: "Casas Bahia",
    pontofrio: "Ponto", extra: "Extra", pichau: "Pichau", terabyteshop: "Terabyte", submarino: "Submarino",
    shoptime: "Shoptime", fastshop: "Fast Shop", carrefour: "Carrefour", aliexpress: "AliExpress",
    shopee: "Shopee", dell: "Dell", lenovo: "Lenovo", girafa: "Girafa", leroymerlin: "Leroy Merlin",
    kalunga: "Kalunga", netshoes: "Netshoes", centauro: "Centauro", samsung: "Samsung", apple: "Apple"
  };

  function host(url) {
    try { return new URL(url).hostname.toLowerCase().replace(/^www\./, ""); } catch (e) { return ""; }
  }

  function nomeLoja(url) {
    var h = host(url);
    for (var k in LOJAS) if (h.indexOf(k) >= 0) return LOJAS[k];
    var p = h.split(".")[0] || "Loja";
    return p.charAt(0).toUpperCase() + p.slice(1);
  }

  function parsePreco(v) {
    if (v == null) return null;
    if (typeof v === "number") return v > 0 ? v : null;
    var s = String(v).replace(/[^\d,.]/g, "");
    if (!s) return null;
    if (s.indexOf(",") >= 0 && s.indexOf(".") >= 0) {
      s = s.lastIndexOf(",") > s.lastIndexOf(".") ? s.replace(/\./g, "").replace(",", ".") : s.replace(/,/g, "");
    } else if (s.indexOf(",") >= 0) {
      s = s.split(",").pop().length <= 2 ? s.replace(/,(?=[^,]*$)/, ".").replace(/,/g, "") : s.replace(/,/g, "");
    } else {
      var partes = s.split(".");
      if (partes.length > 2 || (partes.length === 2 && partes[1].length === 3)) s = s.replace(/\./g, "");
    }
    var n = parseFloat(s);
    return isFinite(n) && n > 0 ? n : null;
  }

  function itensJsonld(doc) {
    var out = [];
    var tags = doc.querySelectorAll('script[type="application/ld+json"]');
    for (var i = 0; i < tags.length; i++) {
      var txt = tags[i].textContent || "", dados;
      try { dados = JSON.parse(txt); } catch (e) {
        try { dados = JSON.parse(txt.replace(/[\u0000-\u001f]+/g, " ")); } catch (e2) { continue; }
      }
      var pilha = [dados];
      while (pilha.length) {
        var d = pilha.pop();
        if (Array.isArray(d)) { pilha.push.apply(pilha, d); continue; }
        if (d && typeof d === "object") {
          out.push(d);
          ["@graph", "mainEntity", "itemListElement", "item"].forEach(function (k) { if (d[k]) pilha.push(d[k]); });
        }
      }
    }
    return out;
  }

  function tipo(d, nome) {
    var t = [].concat(d["@type"] || []);
    return t.some(function (x) { return String(x).toLowerCase() === nome; });
  }

  function precoOffers(offers) {
    if (!offers) return null;
    var lista = [].concat(offers), precos = [];
    lista.forEach(function (o) {
      if (!o || typeof o !== "object") return;
      var disp = String(o.availability || "").toLowerCase();
      if (disp.indexOf("outofstock") >= 0 || disp.indexOf("discontinued") >= 0) return;
      var p = parsePreco(o.price) || parsePreco(o.lowPrice);
      if (!p && o.priceSpecification) {
        [].concat(o.priceSpecification).forEach(function (s) { if (!p && s) p = parsePreco(s.price); });
      }
      if (p) precos.push(p);
      if (o.offers) { var q = precoOffers(o.offers); if (q) precos.push(q); }
    });
    return precos.length ? Math.min.apply(null, precos) : null;
  }

  function meta(doc, nomes) {
    for (var i = 0; i < nomes.length; i++) {
      var n = nomes[i];
      var el = doc.querySelector('meta[property="' + n + '"]') || doc.querySelector('meta[name="' + n + '"]') ||
               doc.querySelector('meta[itemprop="' + n + '"]');
      if (el && el.getAttribute("content")) return el.getAttribute("content").trim();
    }
    return null;
  }

  var REGRAS = [
    ["amazon", ["#corePrice_feature_div .a-price .a-offscreen", "#corePriceDisplay_desktop_feature_div .a-price .a-offscreen",
                "#apex_desktop .a-price .a-offscreen", "#corePrice_mobile_feature_div .a-offscreen", ".a-price .a-offscreen"]],
    ["mercadoli", ["meta[itemprop=price]", ".ui-pdp-price__second-line .andes-money-amount__fraction"]],
    ["kabum", ["h4.finalPrice", "[class*=finalPrice]"]],
    ["pichau", ["[class*=price_vista]", "[class*=price-vista]"]],
    ["terabyte", ["#valVista", ".valVista"]]
  ];

  function regrasLojas(doc, url) {
    var h = host(url);
    for (var i = 0; i < REGRAS.length; i++) {
      if (h.indexOf(REGRAS[i][0]) < 0) continue;
      var sels = REGRAS[i][1];
      for (var j = 0; j < sels.length; j++) {
        var el = doc.querySelector(sels[j]);
        if (el) { var p = parsePreco(el.getAttribute("content") || el.textContent); if (p) return p; }
      }
    }
    return null;
  }

  function extrair(html, url) {
    var doc = new DOMParser().parseFromString(html, "text/html");
    var nome = null, imagem = null, preco = null;
    itensJsonld(doc).forEach(function (d) {
      if (tipo(d, "product") || (d.offers && d.name)) {
        var p = precoOffers(d.offers);
        if (p && !preco) preco = p;
        nome = nome || d.name;
        var img = d.image;
        if (Array.isArray(img)) img = img[0];
        if (img && typeof img === "object") img = img.url;
        imagem = imagem || img;
      } else if (tipo(d, "offer") && !preco) {
        preco = precoOffers(d);
      }
    });
    if (!preco) preco = parsePreco(meta(doc, ["product:price:amount", "og:price:amount", "price"]));
    if (!preco) preco = regrasLojas(doc, url);
    if (!preco) {
      var el = doc.querySelector("[itemprop=price]");
      if (el) preco = parsePreco(el.getAttribute("content") || el.textContent);
    }
    nome = nome || meta(doc, ["og:title", "twitter:title"]) || (doc.title || "").trim();
    imagem = imagem || meta(doc, ["og:image", "twitter:image"]);
    if (imagem && !/^https?:\/\//i.test(imagem)) {
      try { imagem = new URL(imagem, url).href; } catch (e) { imagem = null; }
    }
    if (!preco) throw new Error("Preço não encontrado na página (a loja pode ter bloqueado ou mudado o layout).");
    return {
      nome: String(nome || "Produto").replace(/\s+/g, " ").trim().slice(0, 200),
      preco: Math.round(preco * 100) / 100,
      imagem: imagem || null,
      loja: nomeLoja(url)
    };
  }

  return { extrair: extrair, parsePreco: parsePreco, nomeLoja: nomeLoja };
})();
if (typeof module !== "undefined") module.exports = Scraper;

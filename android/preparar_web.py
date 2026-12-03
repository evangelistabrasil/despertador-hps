#!/usr/bin/env python3
"""Monta a página do app Android a partir do index.html da versão web.

Troca os recursos da internet (Tailwind CDN, ícones Lucide, Google Fonts) por arquivos
locais, para o app funcionar 100% offline, e acrescenta a ponte nativa (android.js).

Uso (precisa de Node/npm):  python3 android/preparar_web.py
Made by Evangelista P. Silva
"""
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DESTINO = os.path.join(RAIZ, "android", "app", "src", "main", "assets")

VERSOES = {"tailwindcss": "3.4.19", "lucide": "0.468.0",
           "@fontsource/inter": "5.2.5", "@fontsource/jetbrains-mono": "5.2.5"}


def trocar(texto, antigo, novo, obrigatorio=True):
    if antigo not in texto:
        if obrigatorio:
            sys.exit(f"Trecho não encontrado no index.html: {antigo[:60]}...")
        return texto
    return texto.replace(antigo, novo)


def main():
    html = open(os.path.join(RAIZ, "index.html"), encoding="utf-8").read()
    config = re.search(r"tailwind\.config = (\{.*?\n\});", html, re.S).group(1)

    # recursos locais no lugar dos da internet
    html = re.sub(r'<script src="https://cdn\.tailwindcss\.com"></script>\n', '<link rel="stylesheet" href="tailwind.css">\n', html)
    html = re.sub(r'<script src="https://unpkg\.com/lucide@latest"></script>\n', '<script src="lucide.min.js"></script>\n', html)
    html = re.sub(r'<link rel="preconnect"[^>]*>\n', "", html)
    html = re.sub(r'<link href="https://fonts\.googleapis\.com/[^>]*>\n', '<link rel="stylesheet" href="fonts.css">\n', html)
    html = re.sub(r"<script>\ntailwind\.config = .*?\n</script>\n", "", html, flags=re.S)
    html = re.sub(r'<link rel="manifest"[^>]*>\n', "", html)
    html = re.sub(r"if\('serviceWorker' in navigator\)\{.*?\}\n", "", html)

    # textos e ajustes do app
    html = trocar(html, "Ativar Tela Bloqueada</span>", "Ativar Alarmes</span>")
    html = trocar(html, 'toque em <em>"Ativar Tela Bloqueada"</em> antes de travar o celular para receber o alerta com a tela apagada.',
                  'toque em <em>"Ativar Alarmes"</em> uma vez para o alerta tocar com o app fechado e a tela bloqueada.')
    html = trocar(html, "toast(`Soneca de 5 min para \"${base}\".`,'warning'); tick(); });",
                  "toast(`Soneca de 5 min para \"${base}\".`,'warning'); tick(); scheduleOSNotifs(); });")
    html = trocar(html, "</script>\n</body>", "</script>\n<script src=\"android.js\"></script>\n</body>")
    if "https://" in re.sub(r'href="https://[^"]*"', "", html.split("<body")[0]):
        sys.exit("Ainda há recursos da internet no <head>.")

    os.makedirs(os.path.join(DESTINO, "fonts"), exist_ok=True)
    open(os.path.join(DESTINO, "index.html"), "w", encoding="utf-8").write(html)
    shutil.copy(os.path.join(RAIZ, "android", "android.js"), DESTINO)

    with tempfile.TemporaryDirectory() as tmp:
        open(os.path.join(tmp, "package.json"), "w").write(json.dumps({"private": True}))
        subprocess.run(["npm", "install", "--silent", "--no-audit", "--no-fund"] +
                       [f"{p}@{v}" for p, v in VERSOES.items()], cwd=tmp, check=True)
        nm = os.path.join(tmp, "node_modules")

        # Tailwind: só as classes usadas na página e no android.js
        open(os.path.join(tmp, "tailwind.config.js"), "w").write(
            "module.exports = Object.assign(" + config + ", { content: "
            + json.dumps([os.path.join(DESTINO, "index.html"), os.path.join(DESTINO, "android.js")]) + " });\n")
        open(os.path.join(tmp, "entrada.css"), "w").write("@tailwind base;\n@tailwind components;\n@tailwind utilities;\n")
        subprocess.run(["npx", "tailwindcss", "-c", "tailwind.config.js", "-i", "entrada.css",
                        "-o", os.path.join(DESTINO, "tailwind.css"), "--minify"], cwd=tmp, check=True)

        shutil.copy(os.path.join(nm, "lucide", "dist", "umd", "lucide.min.js"), DESTINO)

        css = []
        for pacote, familia, pesos in [("inter", "Inter", [400, 500, 600, 700, 800]),
                                       ("jetbrains-mono", "JetBrains Mono", [500, 700, 800])]:
            for p in pesos:
                nome = f"{pacote}-latin-{p}-normal.woff2"
                shutil.copy(os.path.join(nm, "@fontsource", pacote, "files", nome), os.path.join(DESTINO, "fonts", nome))
                css.append(f'@font-face{{font-family:"{familia}";font-style:normal;font-weight:{p};'
                           f'font-display:swap;src:url(fonts/{nome}) format("woff2")}}')
        open(os.path.join(DESTINO, "fonts.css"), "w").write("\n".join(css) + "\n")

    print("Página do app pronta em", DESTINO)


if __name__ == "__main__":
    main()

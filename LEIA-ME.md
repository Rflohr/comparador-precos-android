# Monitor de Preços: app Android

Um app que roda **só no celular**, sem PC e sem servidor. Você cola ou compartilha o link de um produto e, toda vez que abre o app, ele checa os preços e mostra:
- o que **caiu** desde a última checagem
- as **maiores quedas** em relação ao maior preço já registrado
- o **mais barato de cada categoria**
- o que está no **menor preço já visto**, com o histórico em gráfico

Os dados ficam guardados no próprio aparelho.

---

## Passo 1: gerar o APK (uma vez só, pelo GitHub, de graça)

1. Crie uma conta em **https://github.com** (se ainda não tiver).
2. Clique no **+** (canto superior direito) → **New repository**.
   - Nome: `monitor-precos`
   - Deixe **Public** se quiser um link de download que qualquer pessoa abre. Escolha **Private** se só você vai baixar.
   - Clique em **Create repository**.
3. Na página que abrir, clique em **"uploading an existing file"**.
4. **Descompacte o .zip no PC** e arraste para a página **todo o conteúdo de dentro** da pasta `monitor-precos-android`
   (as pastas `.github` e `app` e os arquivos `build.gradle`, `settings.gradle` etc.). Depois clique em **Commit changes**.
   > A pasta `.github` é obrigatória: é ela que manda o GitHub montar o APK. Se ela não aparecer no Windows,
   > ative *Exibir → Itens ocultos* no Explorador de Arquivos.
5. Clique na aba **Actions**. Vai aparecer "Gerar APK" rodando (bolinha amarela). Espere uns **5 minutos** até ficar ✅ verde.
6. Volte para a página inicial do repositório. Na lateral direita, em **Releases**, clique na versão e baixe o **MonitorPrecos.apk**.

> Se der ❌ vermelho no Actions, clique nele, copie a mensagem de erro e mande para o Claude.

## Passo 2: instalar no celular

1. Mande o **MonitorPrecos.apk** pelo WhatsApp (pode ser para você mesmo) ou abra o link da Release direto no celular.
2. Toque no arquivo. O Android vai pedir para **permitir instalar apps desta fonte** (WhatsApp ou Chrome). Permita.
3. Toque em **Instalar**. Se o Play Protect avisar, toque em **Mais detalhes → Instalar mesmo assim**
   (o aviso aparece porque o app não veio da Play Store).

## Como usar

- **Pelo app da loja (o jeito mais fácil):** no Mercado Livre, Amazon, Magalu etc., toque em **Compartilhar → Monitor de Preços**.
  O link já cai no app. Escolha a categoria e toque em **Monitorar**.
- **Copiando o link:** copie o link, abra o app, toque em **Colar** e depois em **Monitorar**.
- Toque num produto para ver o gráfico, mudar a categoria, lançar um preço à mão, checar agora ou remover.
- Toque em **⟳ Atualizar** para checar todos na hora. Ao abrir, o app já checa sozinho o que tiver mais de 2 horas.
- **⋮ → Exportar backup:** manda seus produtos e o histórico por WhatsApp ou e-mail. Para restaurar, copie o texto do backup e use **Importar backup**.

## Atualizar o app depois

Se o Claude mandar uma versão nova, troque os arquivos no GitHub (**Add file → Upload files**). Um APK novo sai sozinho em Releases.
Instale por cima do antigo: **os dados continuam**, porque todas as versões usam a mesma assinatura (`app/monitor-precos.jks`).
Não apague esse arquivo: sem ele, uma versão nova não instala por cima.

## Limitações

- Os preços são checados **quando o app é aberto** (ou no botão Atualizar), não com o celular parado.
- Algumas lojas às vezes bloqueiam leituras automáticas (principalmente Amazon e Casas Bahia), e a Shopee monta a página
  de um jeito que o app não consegue ler. Esses itens aparecem em "Com problema na leitura" e é possível lançar o preço à mão.
- O preço lido é o principal da página (geralmente o à vista ou Pix).

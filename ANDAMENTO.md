# Navega — Andamento do Projeto

Acompanhamento da evolução por **fases testáveis**. Cada fase tem um entregável que você pode
rodar e validar antes de seguir para a próxima.

Legenda: **✅ concluído** · **🧪 aguardando seu teste** · **🚧 em andamento** · **⏳ pendente**

> Especificação: [`ESPECIFICACAO.md`](ESPECIFICACAO.md) · Visão geral: [`README.md`](README.md)

---

## Resumo das fases

| Fase | Tema | Status | Entregável testável |
| :---: | :--- | :---: | :--- |
| **1** | Fundação e leitura | ✅ / 🧪 | Janela com 3 colunas; árvore por `path`; lista completa com rolagem; detalhes somente leitura |
| **2** | Filtros e ordenação | ✅ / 🧪 | Painel de filtros, ordenação por coluna e contagens |
| **3** | Edição | ⏳ | Editar arquivo; lote por diretório/filtro/seleção; transações |
| **4** | Janela SQL | ⏳ | Referência de schema, pré-visualização, transação, whitelist |
| **5** | Segurança e polimento | ⏳ | Modo somente leitura, backup, exportar CSV, atalhos, distribuição |

---

## Fase 1 — Fundação e leitura ✅ (aguardando seu teste 🧪)

### Entregue

- [x] Projeto Gradle multimódulo (`core` + `lwjgl3`) com wrapper (`./gradlew`).
- [x] Janela libGDX/LWJGL3 (1360×800, redimensionável) e skin programática.
- [x] Fontes DejaVu + FreeType com acentuação pt-BR.
- [x] Resolução do caminho do banco (`-Dnavega.db`, `NAVEGA_DB`, busca relativa) + campo **Abrir/Recarregar**.
- [x] Camada de banco assíncrona (`DbExecutor`, thread única) e DAOs (`FileDao`, `DirectoryDao`).
- [x] **Coluna 1 — Diretórios:** árvore derivada de `parent_dir`/`path`, com contagem agregada.
- [x] **Coluna 2 — Arquivos:** tabela com nome, categoria, tamanho, status, label IA, score, duplicata; lista completa com rolagem.
- [x] **Coluna 3 — Detalhes:** todos os campos formatados (bytes, datas, hash, IA, revisão).
- [x] Divisores **arrastáveis** entre as colunas, com faixa de arraste destacada.
- [x] Navegação por **teclado** com foco visual e progressão `Enter`: Diretórios → Arquivos; em Detalhes, volta a Diretórios.
- [x] Alternância de foco entre painéis com `Tab` / `Shift+Tab`.
- [x] Abertura do arquivo selecionado por **duplo clique** ou `Enter` no aplicativo padrão do sistema.
- [x] Barra de resumo global no topo e rodapé com status/erros.
- [x] Testes unitários: árvore de diretórios, DAO (stats/página/nulos), banco inexistente.
- [x] Build e distribuição (`installDist`) OK.

### Como testar

```bash
cd /home/msilva/util/triagem/navega

# 1) testes automatizados (devem passar)
./gradlew :core:test

# 2) abrir a aplicação (usa o triagem_hd.db encontrado automaticamente)
./gradlew lwjgl3:run

# ou aponte explicitamente o banco:
NAVEGA_DB=/home/msilva/util/triagem/triagem_hd.db ./gradlew lwjgl3:run
```

### Roteiro de aceite

1. A janela **“Navega — Triagem HD”** abre sem erros.
2. O caminho do banco aparece na barra superior; o rodapé mostra **“Banco aberto: …”**.
3. A coluna **Diretórios** exibe a árvore; uma pasta com arquivos já vem selecionada.
4. A coluna **Arquivos** lista os arquivos da pasta (ordenados por tamanho desc).
5. Clicar num arquivo preenche a coluna **Detalhes**; **duplo clique** ou `Enter` na coluna **Arquivos** abre o arquivo no aplicativo padrão.
6. A roda do mouse rola os arquivos; `PageUp`/`PageDown` também rolam.
7. Clicar em uma pasta (ou em sua seta) expande/recolhe os subdiretórios e troca a listagem.
8. Alterar o caminho e clicar **Abrir** carrega outro banco; caminho inválido mostra erro no rodapé.
9. Arrastar os divisores entre as colunas redimensiona os painéis.
10. O foco começa em **Diretórios** (título destacado); `Tab`/`Shift+Tab` alternam os painéis; `↑`/`↓` navegam, `←`/`→` recolhem/expandem e `Enter` passa para **Arquivos**; `↑`/`↓` selecionam; `Enter` (ou duplo clique) abre o arquivo; em **Detalhes**, `Enter` volta a **Diretórios**.
11. **Recarregar** reflete alterações feitas no banco por outro programa (ex.: o triador Python).
12. Aplicar filtros (categoria, status, label IA, duplicata, score, tamanho, busca) altera a lista, a contagem e mostra **Filtro ativo**; **Limpar** restaura.
13. **Só nesta pasta** limita o filtro ao diretório selecionado; desmarcado, o filtro é global. Sem filtros, a lista continua restrita à pasta.
14. Clicar nos cabeçalhos ordena por qualquer coluna, alterna a direção e exibe `↑`/`↓`.

### Limitações conhecidas desta fase

- Somente **leitura** (edição chega na Fase 3).
- Árvore montada em memória (ok para dezenas de milhares de diretórios; lazy loading ainda pendente).
- Sem multi-seleção ainda (Fase 3).
- Coluna 2 lista os arquivos **diretos** da pasta selecionada (subárvore entra na Fase 3).
- A árvore vem **somente do banco**: diretórios sem arquivos indexados (pastas vazias) não aparecem.

---

## Fase 2 — Filtros e ordenação ✅ (aguardando seu teste 🧪)

Objetivo: refinar a lista sem navegar pasta a pasta.

- [x] Painel de filtros: categoria, status, label IA, duplicata, score mínimo, tamanho mínimo, busca.
- [x] Combinar filtro com o diretório selecionado (checkbox **Só nesta pasta**).
- [x] Ordenação por coluna (clique no cabeçalho, com indicador `↑`/`↓`).
- [x] Contagem total do filtro e indicador de filtro ativo.
- [x] Lista completa com rolagem vertical e horizontal (botões **Anterior/Próxima** removidos a pedido).
- [x] Árvore com todos os diretórios indexados expandidos e clique selecionando/abrindo subpastas.
- [x] Roda do mouse ativa ao passar o cursor por qualquer painel; clique não reposiciona a árvore.
- [x] Detalhes com quebra de linha, rolagem vertical e blocos para valores sem espaços.
- [ ] Árvore com carga *lazy* por nível (adiada; não bloqueia o aceite).

**Aceite:** aplicar filtros altera a lista e o total; ordenar por qualquer coluna funciona; nada é gravado.

---

## Fase 3 — Edição ⏳

- [ ] Editar `review_status` e `notes` de um arquivo na coluna 3.
- [ ] Edição em lote por **diretório (subárvore)**, por **filtro** e por **seleção** (Shift/Ctrl).
- [ ] Diálogo com contagem de afetados, pré-visualização e transação (`commit`/`rollback`).
- [ ] Atualização da lista após salvar.

**Aceite:** alterações persistem no banco; contagem de afetados confere; erro faz rollback; nada além de `review_status`/`notes` é alterado.

---

## Fase 4 — Janela SQL ⏳

- [ ] Janela com editor multilinha e histórico.
- [ ] Painel de referência via `PRAGMA table_info(files)` (tabela + colunas + editável/somente leitura).
- [ ] Pré-visualizar afetados (executa e faz rollback).
- [ ] Executar em transação com **Commit/Rollback** explícitos.
- [ ] Whitelist de `UPDATE` (`review_status`, `notes`), `WHERE` obrigatório, bloqueio de `DELETE/DROP/ALTER/...`.

**Aceite:** SELECT/UPDATE permitidos funcionam; instruções proibidas são rejeitadas; fechar sem decidir faz rollback.

---

## Fase 5 — Segurança e polimento ⏳

- [ ] Modo somente leitura (toggle) e backup automático antes da 1ª escrita.
- [ ] Exportar CSV do filtro atual.
- [ ] Atalhos restantes (`F5`, `Ctrl+F`, `Ctrl+Enter`, `Esc`).
- [ ] Ajustes de UX (padding, larguras, mensagens) e empacotamento final.

**Aceite:** backup gerado antes de escrever; CSV exportado; atalhos funcionam; distribuição executa fora do Gradle.

---

## Registro de progresso

### 2026-12-13 — Fase 1 implementada

- Estrutura Gradle criada; wrapper gerado (Gradle 8.6).
- libGDX 1.12.1 + `sqlite-jdbc` 3.55.0.0 integrados.
- UI de 3 colunas, camada de banco assíncrona e testes unitários.
- `./gradlew build` e `./gradlew :core:test` passam.
- Teste de fumaça: aplicação permaneceu aberta por 12s sem exceções (execução via `installDist`).

### 2026-12-13 — UI: divisores e teclado

- Painéis redimensionáveis com divisor de 8 px e destaque de foco no título.
- Foco inicial em **Diretórios**; `Enter` percorre Diretórios → Arquivos → Detalhes → Diretórios.
- Setas, `Home`/`End` e `PageUp`/`PageDown` implementados nos três painéis.
- `Enter` no campo do banco abre o banco informado.
- Caracteres de travessão, bullet e setas incluídos na geração da fonte.
- `./gradlew :core:test :lwjgl3:installDist` OK; teste de fumaça de 10s sem exceções.

### 2026-12-13 — Abertura de arquivos

- **Duplo clique** e `Enter` na lista abrem o arquivo selecionado no aplicativo padrão
  (`xdg-open`, com fallback para `java.awt.Desktop`).
- `Enter` em Arquivos não troca mais o foco para Detalhes; o foco permanece na lista.
- Arquivo ausente ou falha de abertura geram mensagem no rodapé.

### 2026-12-13 — Tab entre painéis

- `Tab` avança e `Shift+Tab` retrocede o foco entre Diretórios, Arquivos e Detalhes.
- No campo do banco, `Tab` leva a Diretórios e `Shift+Tab` leva a Detalhes.

### 2026-12-13 — Fase 2: filtros e ordenação

- Barra de filtros com categoria, status, label IA, duplicata, score mínimo, tamanho mínimo e busca.
- Filtros usam prepared statements e podem ser combinados com o diretório selecionado
  (**Só nesta pasta**) ou aplicados globalmente.
- Contagem e lista respeitam o mesmo `WHERE`; o indicador **Filtro ativo** mostra o escopo.
- Cabeçalhos ordenáveis com `↑`/`↓`; direção padrão por coluna e recarga a partir da página 1.
- Novos estilos de `SelectBox`, `List`, `Slider` e `CheckBox` no skin.
- Testes de DAO cobrem filtros, busca com escape de `LIKE`, ordenação, paginação e valores distintos.
- `./gradlew :core:test :lwjgl3:installDist` OK; teste de fumaça de 10s sem exceções.

## Próximo passo

Concluir a carga *lazy* da árvore (opcional, escala) e iniciar a **Fase 3 (edição de
`review_status`/`notes`)**, preservando o escopo DB-only. As pastas vazias de `COMPROVANTES`
só apareceriam com uma augmentação opcional por leitura do filesystem.

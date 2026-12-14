# Navega — Especificação de Software

> Aplicativo desktop em **Java + libGDX (Scene2D)** para **navegar, filtrar e revisar** o banco
> SQLite `triagem_hd.db` produzido pelo *Triador Local de Diretórios* (ver `../README.md`).
>
> **Filosofia herdada do triador:** 100% local/offline, **zero exclusão automática** e
> **nenhum arquivo do disco é apagado**. O Navega apenas lê e edita metadados de revisão.

---

## 1. Visão geral e escopo

### 1.1 Objetivo

Oferecer uma interface gráfica fluida para o **revisor humano** da triagem:

- navegar pela árvore de diretórios inferida do campo `path`/`parent_dir`;
- listar e ordenar os arquivos de um diretório;
- inspecionar todos os metadados de um arquivo;
- aplicar decisões de revisão (`review_status`, `notes`) individualmente, por diretório,
  por seleção ou por filtro;
- executar `UPDATE`/`SELECT` controlados por SQL, com pré-visualização e transação.

### 1.2 Não-objetivos (fora do escopo)

- Varrer o disco, calcular `SHA-256`, chamar `ffprobe` ou a IA local (Ollama).
  Isso continua sendo responsabilidade de `triador_hd_local-v3.py`.
- Excluir, mover ou renomear arquivos no disco.
- Excluir linhas do banco (`DELETE`) ou alterar o schema (`ALTER`/`DROP`/`CREATE`).
- Sincronização em nuvem ou qualquer tráfego de rede (exceto download de dependências no build).

### 1.3 Premissas

- O banco já existe e segue o schema da seção 3 (gerado pelo triador Python).
- O app roda no desktop (Linux Fedora como alvo primário), Java 17+.
- O banco pode estar em uso simultâneo pelo Python em modo WAL; o app deve tolerar isso.

### 1.4 Público-alvo

Usuário que já rodou o triador e agora precisa revisar milhares de arquivos e decidir o que
manter/descartar, sem editar SQL manualmente o tempo todo.

---

## 2. Glossário

| Termo | Significado |
| :--- | :--- |
| **Triagem** | Processo de catalogar, deduplicar e classificar arquivos de um disco. |
| **Categoria** | Classe do arquivo por extensão: `image`, `video`, `audio`, `document`, `archive`, `temp_or_log`, `other`. |
| **Duplicata** | Cópia exata detectada por `SHA-256`; `is_duplicate = 1` marca as cópias extras. |
| **Grupo de duplicata** | Prefixo de 12 caracteres do `SHA-256` (`duplicate_group`). |
| **Label IA** | Categoria curta gerada pela IA local (`ai_label`). |
| **Score inútil** | `ai_useless_score` de 0 a 100 (chance de ser descartável). |
| **Status de revisão** | `review_status`: decisão humana (`pending`, `keep`, `candidate_delete`, `quarantined`). |
| **Diretório** | Valor distinto de `parent_dir` (pasta que contém diretamente os arquivos). |
| **Filtro ativo** | Conjunto de critérios que define a lista corrente de arquivos. |
| **Escopo de lote** | Conjunto de linhas afetadas por uma edição em lote: diretório, seleção ou filtro. |

---

## 3. Modelo de dados

### 3.1 Tabela `files`

Origem: `../README.md` e `init_db()` de `triador_hd_local-v3.py`. O app **não cria** a tabela;
apenas a consome. Se a tabela não existir, exibe erro de schema e não permite escrita.

| Coluna | Tipo SQLite | Nulo | Semântica | Editável no app |
| :--- | :--- | :---: | :--- | :---: |
| `id` | INTEGER PK AUTOINCREMENT | não | Identificador interno | não |
| `path` | TEXT UNIQUE | não | Caminho absoluto do arquivo | não |
| `parent_dir` | TEXT | não | Pasta que contém o arquivo | não |
| `filename` | TEXT | não | Nome do arquivo | não |
| `ext` | TEXT | não | Extensão em minúsculas (`.jpg`) | não |
| `category` | TEXT | não | Categoria (§3.3) | não |
| `size_bytes` | INTEGER | não | Tamanho em bytes | não |
| `mtime` | REAL | não | Data de modificação (epoch segundos) | não |
| `atime` | REAL | não | Data de acesso (epoch segundos) | não |
| `sha256` | TEXT | sim | Hash SHA-256 completo | não |
| `is_duplicate` | INTEGER | não | `0` original / `1` cópia | não |
| `duplicate_group` | TEXT | sim | Prefixo do hash (12 chars) | não |
| `media_duration_sec` | REAL | sim | Duração de áudio/vídeo | não |
| `ai_label` | TEXT | sim | Rótulo curto da IA | não |
| `ai_summary` | TEXT | sim | Resumo de 1 frase da IA | não |
| `ai_useless_score` | INTEGER | sim | 0–100 | não |
| `review_status` | TEXT | não | Decisão humana (§3.4) | **sim** |
| `notes` | TEXT | sim | Anotações livres | **sim** |
| `scanned_at` | TEXT | não | ISO-8601 da varredura | não |

### 3.2 Índices existentes

`idx_size(size_bytes)`, `idx_sha256(sha256)`, `idx_category(category)`, `idx_status(review_status)`.

> O app **não cria nem remove** índices. Consultas devem aproveitar os existentes.

### 3.3 Domínio de `category`

`image`, `video`, `audio`, `document`, `archive`, `temp_or_log`, `other`.

### 3.4 Domínio de `review_status` (decisão registrada)

Conjunto canônico adotado: `pending`, `keep`, `candidate_delete`, `quarantined`.

> **Compatibilidade:** o visualizador Python antigo grava `reviewed`. O Navega **tolera** e
> exibe esse valor legado, mas os seletores oferecem apenas o conjunto canônico. Não há migração
> automática de dados.

### 3.5 Regras de integridade

- `ai_useless_score` sempre em `[0, 100]` quando não nulo.
- `is_duplicate` sempre `0` ou `1`.
- `path` é único; o app nunca o altera.
- Datas em `mtime`/`atime` são epoch-segundos (REAL), exibidas no fuso local.
- `duplicate_group` só faz sentido quando `sha256` não é nulo.

---

## 4. Arquitetura técnica

### 4.1 Tecnologias

| Item | Escolha |
| :--- | :--- |
| Linguagem | Java 17+ (toolchain recomendada: 21) |
| Build | Gradle (multimódulo `core/` + `lwjgl3/`) + wrapper |
| UI | libGDX 1.12.1, backend LWJGL3, Scene2D (`Stage`, `SplitPane`, `Tree`, `Table`, `ScrollPane`, `Window`) |
| Fontes | FreeType + `DejaVuSans.ttf` (suporte a acentos pt-BR) |
| Banco | `org.xerial:sqlite-jdbc` (JDBC) |
| Logs | `slf4j-api` + `slf4j-simple` |

### 4.2 Organização de pacotes

```
br.local.navega
├── NavegaApp                # ciclo de vida libGDX (ApplicationAdapter)
├── config/AppConfig         # resolução do caminho do banco, constantes
├── db/
│   ├── Database             # conexão SQLite + PRAGMAs
│   ├── DbExecutor           # executor de thread única p/ acesso ao banco
│   ├── FileDao              # consultas de arquivos e estatísticas
│   ├── DirectoryDao         # agregação por parent_dir
│   └── Stats                # totais globais
├── model/
│   ├── FileRecord           # uma linha de files
│   ├── DirAgg               # (parent_dir, fileCount, sizeBytes)
│   ├── DirNode              # nó da árvore de diretórios
│   └── DirectoryTreeBuilder  # monta a árvore a partir de DirAgg
├── ui/
│   ├── UiSkin               # skin programática (sem assets binários)
│   ├── MainView             # orquestra as 3 colunas + barra superior/status
│   ├── DirectoryPane        # coluna 1
│   ├── FilesPane            # coluna 2
│   └── DetailsPane          # coluna 3
└── util/FormatUtil          # bytes, datas, textos
```

### 4.3 Concorrência e threading

- **Toda** operação de banco roda em `DbExecutor` (thread única `navega-db`), serializando
  leituras/escritas e evitando `SQLITE_BUSY`.
- Resultados voltam à thread de render via `Gdx.app.postRunnable`.
- A UI nunca bloqueia no JDBC; consultas mostram indicador de carregamento no rodapé.
- Escritas são sempre transacionais (`autoCommit=false` → `commit`/`rollback`).
- PRAGMAs de conexão: `busy_timeout=5000`, `journal_mode=WAL`, `synchronous=NORMAL`.

### 4.4 Build e execução

```bash
./gradlew lwjgl3:run        # executa
./gradlew build             # compila + testes
./gradlew lwjgl3:installDist  # gera distribuição executável em lwjgl3/build/install
```

Assets em `assets/` (fontes) entram no classpath e no `dist`.

### 4.5 Configuração do banco

Ordem de precedência:

1. `-Dnavega.db=/caminho/triagem_hd.db`
2. variável de ambiente `NAVEGA_DB`
3. busca automática por `triagem_hd.db`, `../triagem_hd.db`, `../../triagem_hd.db`
4. fallback `./triagem_hd.db`

O caminho também é editável na barra superior com botão **Abrir**.

---

## 5. Layout da interface (3 agrupamentos)

Barra superior: caminho do banco + **Abrir** + **Recarregar** + resumo global.
Rodapé: diretório selecionado, contagem, mensagens/erros.
Os divisores verticais entre as colunas são **arrastáveis** para redimensionar os painéis.

```
┌──────────────────────────────────────────────────────────────────────────────┐
│ [Banco: /caminho/triagem_hd.db] [Abrir] [Recarregar]      2.261 • 4,5 GB • 12 │
├───────────────┬──────────────────────────────────────┬───────────────────────┤
│ 1) DIRETÓRIOS │ 2) ARQUIVOS                           │ 3) DETALHES           │
│ (Tree por     │ (tabela completa do diretório/filtro)│ (todos os campos do   │
│  path)        │                                       │  arquivo selecionado) │
│              │                                       │                       │
│ ▸ /          │ nome | cat | tam | status | IA ...    │ id, path, sha256...   │
│   ▸ run      │ foto.jpg | image | 2,3 MB | pending   │ review_status (edição)│
│     ▸ media  │ ...                                   │ notes (edição)        │
│              │ (rola V/H; sem paginação)            │ [Salvar]              │
└───────────────┴──────────────────────────────────────┴───────────────────────┘
```

### 5.1 Coluna 1 — Diretórios (navegação por `path`)

- Constrói uma floresta a partir de **todos** os valores de `parent_dir`; cada nível intermediário
  (ancestral) é sintetizado a partir do caminho (`/run/media/usuario/HD/sub`).
- Cada nó exibe `nome (totalCount)` onde `totalCount` agrega arquivos da subárvore.
- Selecionar um nó carrega, na coluna 2, os arquivos **diretos** daquele `parent_dir`.
- A árvore é derivada **exclusivamente** do banco: diretórios sem nenhum arquivo indexado
  (pastas vazias, por exemplo) não existem em `files` e, portanto, não aparecem.
- Teclado: `↑`/`↓` percorrem os nós visíveis; `←` recolhe (ou vai ao pai); `→` expande
  (ou vai ao primeiro filho); `Enter` passa o foco para a coluna 2.
- Expansão via ícones `+`/`-` ou clique no nome; todos os nós indexados vêm expandidos.
- A roda do mouse rola a árvore assim que o cursor entra no painel.
- **Fase 1:** árvore montada em memória (adequada a dezenas de milhares de diretórios).
  **Fase 2+:** carga *lazy* por nível e virtualização para bases gigantes.

### 5.2 Coluna 2 — Arquivos

- Cabeçalho com colunas: `Nome`, `Categoria`, `Tamanho`, `Status`, `IA Label`, `Score`, `Dup`; rola junto na horizontal para manter o alinhamento.
- Linhas ordenáveis (clique no cabeçalho, com indicador `↑`/`↓`) — `ORDER BY` parametrizado.
- Lista completa com rolagem vertical e horizontal quando necessário (sem botões de paginação); o título mostra `Arquivos (N)`.
- Seleção de linha atualiza a coluna 3; **duplo clique** abre o arquivo no aplicativo padrão.
  Multi-seleção (Shift/Ctrl) entra na Fase 3.
- Teclado: `↑`/`↓` selecionam linhas; `PageUp`/`PageDown` rolam a lista;
  `Home`/`End` vão ao primeiro/último; `Enter` abre o arquivo selecionado, mantendo o foco na coluna 2.
- Nome longo usa elipse; quando o painel fica estreito, a tabela aumenta e pode ser rolada na horizontal.

### 5.3 Coluna 3 — Detalhes

- Somente leitura na Fase 1: `id`, `filename`, `path`, `parent_dir`, `ext`, `category`,
  `size_bytes` (bruto + humano), `mtime`, `atime`, `scanned_at`, `sha256`, `is_duplicate`,
  `duplicate_group`, `media_duration_sec`, `ai_label`, `ai_summary`, `ai_useless_score`,
  `review_status`, `notes`.
- Valores longos quebram linha conforme a largura disponível; valores sem espaços (ex.: SHA-256) são divididos em blocos. O painel rola verticalmente e, se necessário, horizontalmente.
- A partir da Fase 3: `review_status` (SelectBox) e `notes` (TextArea) editáveis com **Salvar**.
- Teclado: `↑`/`↓` rolam os detalhes; `←` volta para a coluna 2; `Enter` retorna à coluna 1.

---

## 6. Filtros

Barra de filtros (Fase 2), acima das três colunas, com os critérios abaixo, combinados por `AND`:

| Filtro | Controle | SQL |
| :--- | :--- | :--- |
| Categoria | SelectBox | `category = ?` |
| Status de revisão | SelectBox | `review_status = ?` |
| Label IA | SelectBox | `ai_label = ?` |
| Duplicata | Todos/Sim/Não | `is_duplicate = ?` |
| Score mínimo | Slider 0–100 | `ai_useless_score >= ?` |
| Tamanho mínimo | Campo MB | `size_bytes >= ?` |
| Busca | TextField | `(filename LIKE ? OR path LIKE ?)` |

- Sempre **prepared statements**; nenhuma concatenação de valores; `LIKE` com escape de `%`, `_` e `\`.
- O mesmo `WHERE` é reutilizado pelos escopos de lote (seção 7) e pela contagem total.
- **Só nesta pasta** combina o filtro com o diretório selecionado; desmarcado, o filtro é global.
  Sem filtros ativos, a lista permanece restrita ao diretório selecionado.

---

## 7. Edição de campos

### 7.1 Campos editáveis

Apenas os campos de **controle humano**: `review_status` e `notes`. Demais colunas são
somente leitura, preservando hashes, categorias e resultados da IA.

### 7.2 Três escopos de lote

1. **Por arquivo (individual):** edição direta na coluna 3.
2. **Por diretório:** aplica a todos os arquivos da subárvore do diretório selecionado
   (`path` começa com o prefixo do diretório + separador).
3. **Por filtro/seleção:** aplica a todas as linhas que casam com o filtro ativo ou apenas às
   linhas marcadas na coluna 2.

### 7.3 Diálogo de edição em lote

- Mostra o escopo e a **contagem de afetados** antes de aplicar.
- `review_status`: manter, definir valor canônico.
- `notes`: manter, substituir, acrescentar ou limpar.
- Fluxo: *Pré-visualizar contagem* → *Aplicar* (transação) → mensagem com `rows affected`.
- Toda operação é atômica; erro ⇒ `rollback` e mensagem no rodapé.

---

## 8. Janela de SQL

### 8.1 Composição

- **Painel de referência** gerado por `PRAGMA table_info(files)`: nome da tabela `files`,
  cada coluna, tipo e marcação `editável` (`review_status`, `notes`) ou `somente leitura`.
- **Editor** multilinha monoespaçado com histórico das últimas instruções.
- Botões: **Pré-visualizar**, **Executar**, **Commit**, **Rollback**, **Limpar histórico**.
- Rótulo de estado: instrução reconhecida, linhas afetadas, erros do SQLite.

### 8.2 Fluxo seguro

1. **Pré-visualizar:** valida a instrução; abre transação; executa; lê `changes()`; faz
   `rollback`; exibe "N linhas seriam afetadas".
2. **Executar:** abre transação, executa e mantém a transação aberta, exibindo `N` afetadas.
3. **Commit / Rollback:** encerra explicitamente a transação. Fechar a janela sem decidir faz
   `rollback`.

### 8.3 Regras de segurança

- **Uma instrução por vez** (sem scripts multi-statement).
- Instruções permitidas: `SELECT` e `UPDATE`.
- `UPDATE` restrito às colunas `review_status` e `notes` (whitelist).
- `WHERE` obrigatório em `UPDATE`; ausência exige confirmação explícita ("tem certeza?").
- Bloqueadas: `DELETE`, `DROP`, `ALTER`, `CREATE`, `INSERT`, `REPLACE`, `ATTACH`, `PRAGMA`,
  `VACUUM`, `REINDEX` e comentários que escondam outra instrução.
- Violação ⇒ mensagem clara e nenhuma execução.

---

## 9. Invariantes de segurança

1. **Nunca** apagar arquivos no disco.
2. **Nunca** apagar linhas do banco (`DELETE` bloqueado).
3. Escrita só nas colunas `review_status` e `notes`.
4. Toda escrita em transação com `commit`/`rollback` explícitos.
5. Modo **somente leitura** opcional na configuração (abre a conexão sem permitir escrita).
6. Backup opcional antes da primeira escrita da sessão: `PRAGMA wal_checkpoint(TRUNCATE)` e
   cópia para `triagem_hd.db.bak-<timestamp>`.
7. `busy_timeout` para conviver com o triador Python em WAL.
8. Erros de escrita nunca deixam transação aberta ao fechar a janela/app.

---

## 10. Casos de uso

| ID | Caso de uso | Fluxo resumido | Critério de aceite |
| :--- | :--- | :--- | :--- |
| UC-01 | Abrir banco | Informar caminho → validar schema → carregar resumo + árvore | Título/rodapé mostram caminho e totais; erro claro se inválido |
| UC-02 | Navegar diretórios | Expandir árvore → selecionar pasta | Coluna 2 lista os arquivos diretos da pasta |
| UC-03 | Filtrar arquivos | Ajustar filtros → aplicar | Lista e contagem refletem os critérios (Fase 2) |
| UC-04 | Ver detalhes | Clicar num arquivo | Coluna 3 mostra todos os campos formatados |
| UC-05 | Editar arquivo | Alterar status/notes → Salvar | Linha persiste no banco e na tabela |
| UC-06 | Editar por diretório | Selecionar pasta → editar em lote | Todos os arquivos da subárvore recebem o valor |
| UC-07 | Editar por filtro/seleção | Aplicar filtro/marcar linhas → editar em lote | Apenas afetados são atualizados; contagem confere |
| UC-08 | SQL controlado | Escrever UPDATE/SELECT → pré-visualizar → commit | Afetados conferem; instruções proibidas são rejeitadas |
| UC-09 | Exportar CSV (opcional) | Exportar filtro atual | Arquivo CSV com colunas principais |
| UC-10 | Recarregar | Botão Recarregar | Árvore/lista refletem o estado atual do banco |

---

## 11. Requisitos não-funcionais

- **Responsividade:** operações de banco assíncronas; UI a 60 FPS; indicador durante cargas.
- **Escala:** consultas assíncronas e indexadas; a lista completa em memória atende bem a
  dezenas de milhares de linhas. Para bases muito grandes, evoluir para virtualização/rolagem
  incremental e árvore lazy nas fases seguintes.
- **Idioma:** interface em pt-BR, com acentuação correta (FreeType/DejaVu).
- **Robustez:** banco ausente, schema divergente, banco bloqueado e SQL inválido geram
  mensagens claras sem travar.
- **Portabilidade:** foco Linux/Fedora; LWJGL3 desktop.
- **Empacotamento:** `./gradlew lwjgl3:run` e `./gradlew lwjgl3:installDist`.

---

## 12. Atalhos de teclado

| Atalho | Ação |
| :--- | :--- |
| `↑` / `↓` | Navegam no painel com foco (diretórios, linhas de arquivos ou rolagem dos detalhes) |
| `←` / `→` | Diretórios: recolher/expandir; Detalhes: voltar/avançar de painel |
| `Home` / `End` | Primeiro/último item do painel |
| `PageUp` / `PageDown` | Rola arquivos ou detalhes |
| `Tab` | Próximo painel: Diretórios → Arquivos → Detalhes → Diretórios |
| `Shift+Tab` | Painel anterior: Diretórios → Detalhes → Arquivos → Diretórios |
| `Enter` (Diretórios) | Passa o foco para Arquivos |
| `Enter` / duplo clique (Arquivos) | Abre o arquivo selecionado no aplicativo padrão |
| `Enter` (Detalhes) | Volta o foco para Diretórios |
| `Enter` (campo do banco) | Abre o banco informado |
| `F5` | Recarregar banco/árvore (Fase 5) |
| `Ctrl+F` | Focar busca (Fase 2) |
| `Ctrl+Enter` | Executar SQL na janela SQL (Fase 4) |
| `Esc` | Fechar diálogo/janela (Fases 3–4) |

O foco inicial é o painel **Diretórios**, indicado pelo título destacado; clicar em um painel
também move o foco para ele. `Tab` e `Shift+Tab` percorrem os painéis em qualquer ordem.

---

## 13. Estratégia de testes

- **Unitários (JUnit 5)** sobre SQLite temporário criado com o schema do triador:
  - montagem e agregação da árvore de diretórios;
  - montagem do `WHERE` dos filtros;
  - listagem completa e contagem;
  - contagem de afetados em edição em lote;
  - validador SQL (bloqueios, whitelist, exigência de `WHERE`).
- **Checklist manual de UI** por fase (ver `ANDAMENTO.md`).
- **Build limpo** obrigatório antes de marcar fase concluída.

---

## 14. Fases de entrega

| Fase | Tema | Entregável testável |
| :--- | :--- | :--- |
| **1** | Fundação e leitura | Janela com 3 colunas, árvore por `path`, lista completa com rolagem, detalhes read-only |
| **2** | Filtros e ordenação | Painel de filtros, ordenação por coluna, contagens |
| **3** | Edição | Editar arquivo; lote por diretório/filtro/seleção; transações |
| **4** | Janela SQL | Referência de schema, pré-visualização, transação, whitelist |
| **5** | Segurança e polimento | Modo somente leitura, backup, exportar CSV, atalhos, distribuição |

O progresso detalhado, com critérios de teste por fase, fica em `ANDAMENTO.md`.

---

## 15. Riscos e questões em aberto

- **Schema evolutivo:** se `files` ganhar colunas, `FileRecord`/mapeamento precisam acompanhar.
  Mitigação: introspecção via `PRAGMA` e tolerância a colunas ausentes.
- **Concorrência WAL:** triador Python e Navega podem escrever ao mesmo tempo. Mitigação:
  `busy_timeout`, transações curtas, escrita serializada.
- **Bases gigantes:** árvore/lista em memória pode pesar. Mitigação: fases 2+ com lazy loading
  e virtualização.
- **Lista completa:** a paginação foi removida a pedido; a rolagem vertical basta para o
  volume atual. Para bases muito grandes, reavaliar paginação/virtualização.
- **Acentuação:** depende do TTF empacotado; já resolvido com DejaVu + FreeType.

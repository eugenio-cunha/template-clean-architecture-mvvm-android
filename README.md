# Genesis

> Template base da B256 para novos projetos Android nativos.

Genesis **não é um app finalizado** — é um ponto de partida: arquitetura, convenções de build e stack tecnológica já configuradas e prontas para clonar/adaptar ao iniciar um novo projeto nativo.

## Estrutura de módulos

```
Genesis/
├── app/            # Módulo de aplicação: Activity, Application, product flavors
├── presentation/   # UI (Compose), ViewModels, navegação, design system
├── domain/         # Regras de negócio: entities, interfaces, usecases (Kotlin/JVM puro)
├── data/           # Implementação de repositories, network, database, datastore, DI
└── build-logic/    # Convention plugins do Gradle (build-logic/convention)
```

Dependências entre módulos (veja também os grafos completos em cada `README.md` de módulo):

```
:app ──> :presentation, :domain, :data
:data ──> :domain
:presentation ──> :domain
:domain (sem dependências de outros módulos do projeto)
```

## Arquitetura

Modularização em camadas, com `:domain` no centro — um módulo Kotlin/JVM puro, sem dependência do framework Android, testável isoladamente:

| Módulo | Papel | Plugin de convenção |
|---|---|---|
| `:domain` | Entidades, contratos (`interfaces`) e casos de uso (`usecases`). Não depende de nenhum outro módulo. | `b256.jvm.library` |
| `:data` | Implementa os contratos do `:domain`: rede (Retrofit), banco local (Room), preferências (DataStore), repositories e módulos de DI (Hilt). | `b256.android.library` + `b256.android.room` + `b256.hilt` |
| `:presentation` | Telas em Compose, `ViewModel`s, navegação (Navigation3) e design system (tema, cores, tipografia, dimens). | `b256.presentation` (aplica `b256.android.library` + Compose + Hilt internamente) |
| `:app` | Módulo de aplicação: `Application`, `Activity`, product flavors, monta a árvore de navegação e o tema. | `b256.android.application` + `b256.android.compose` + `b256.flavors` + `b256.hilt` |

## Padrões utilizados

- **Repository pattern** — contrato em `domain/interfaces` (ex.: `SettingsRepository`), implementação em `data/repositories` (ex.: `SettingsRepositoryImpl`), ligados via Hilt `@Binds` (`data/di/RepositoryModule.kt`).
- **UseCase pattern** — casos de uso em `domain/usecases` como `operator fun invoke()` (ex.: `GetThemeUseCase`), injetados diretamente em `ViewModel`s.
- **MVVM + Compose** — `@HiltViewModel`s expõem `StateFlow` de UI state (ex.: `MainActivityViewModel`, `MainActivityUiState`); telas Compose com uma versão pública "stateful" (usa `hiltViewModel()`) e uma privada "stateless" que recebe callbacks (ex.: `HomeScreen`).
- **Sealed result type** — `Resource<T>` (`Success` / `Failure` / `Loading`) em `domain/entities` para representar o resultado de operações assíncronas.
- **Mapper pattern** — conversão entre modelos de infraestrutura e entidades de domínio (ex.: `data/network/mapper/PingMapper.kt`, `data/database/mapper/TelemetryMapper.kt`), mantendo o `:domain` livre de detalhes de rede/banco.
- **Injeção de dependência com Hilt** — módulos de DI concentrados em `data/di` (`NetworkModule`, `DatabaseModule`, `DataStoreModule`, `RepositoryModule`); `@HiltAndroidApp` em `B256Application`; `@AndroidEntryPoint` em `MainActivity`.
- **Navegação com Navigation3** — cada feature expõe seu próprio `NavKey` + `EntryProviderScope` (ex.: `presentation/home/navigation/HomeNavigation.kt`), registrados centralmente em `presentation/navigation/Navigation.kt`.
- **Convention plugins (`build-logic`)** — toda configuração de build repetida (Android, Compose, Hilt, Room, JVM, flavors, geração de grafos, formatação/lint) fica centralizada em plugins Gradle próprios sob `build-logic/convention`, aplicados por id (`b256.*`) em cada módulo — evita duplicar `build.gradle.kts`.

## Stack tecnológica

- **Kotlin** 2.4.10 · **AGP** 9.3.1 · **KSP**
- **Jetpack Compose** (BOM 2026.08.00) + **Material 3**
- **Navigation3**
- **Hilt** 2.60.1 — injeção de dependência
- **Room** 2.8.4 — banco de dados local
- **Retrofit** 3.0.0 + **OkHttp** 5.5.0 + **kotlinx.serialization** — camada de rede
- **Jetpack DataStore** (Preferences) — persistência leve de configurações
- **Kotlinx Coroutines / Flow**
- `compileSdk` 37 · `minSdk` 29 · `targetSdk` (app) 37

## Product flavors

Dimensão `contentType` (`AndroidApplicationFlavorsConventionPlugin`), aplicada só ao `:app`:

- `develop` — `applicationIdSuffix = ".develop"`
- `production`

## Testes

O plugin de convenção `b256.android.test` (`AndroidTestConventionPlugin`) centraliza as dependências de teste e é aplicado nos 4 módulos (`:domain`, `:data`, `:presentation`, `:app`). Ele detecta, via `pluginManager.withPlugin(...)`, quais dependências fazem sentido em cada módulo:

| Sempre (`testImplementation`) | Só em módulos Android | Só com Room | Só com Hilt-Android | Só com Compose |
|---|---|---|---|---|
| JUnit4, `kotlin-test`, `kotlinx-coroutines-test`, MockK, Turbine | Robolectric + `androidx-test-core` (`testImplementation`); JUnit4 instrumentado, Espresso, MockK-Android, `coroutines-test` (`androidTestImplementation`) | `room-testing` | `hilt-android-testing` (`androidTestImplementation`) | BOM + `ui-test-junit4` (`androidTestImplementation`) + `ui-test-manifest` (`debugImplementation`) |

Testes de referência já implementados, um por padrão do template:

- **`:domain`** — `GetThemeUseCaseTest` (caso de uso, MockK + Turbine), `ThemeTest` (lógica pura de enum).
- **`:data`** — `PingMapperTest`/`TelemetryMapperTest`/`InstantConverterTest` (funções puras), `SettingsRepositoryImplTest` (repository, MockK), `PreferencesDataSourceTest` (DataStore com arquivo temporário, sem Android), `NetworkImplTest` (Retrofit real contra `MockWebServer`), `TelemetryDaoTest` (Room em memória sob **Robolectric**, sem emulador).
- **`:presentation`** — `HomeScreenTest` (UI em Compose, `androidTest`, via `ComposeTestRule`).
- **`:app`** — `MainActivityViewModelTest` (`StateFlow` com Turbine + `MutableSharedFlow` para observar o estado `Loading` antes do `Success`), `MainActivityUiStateTest` (lógica pura de tema claro/escuro).

```bash
# Unitários (JVM) de um módulo
./gradlew :data:testDebugUnitTest

# Unitários de todos os módulos
./gradlew test

# Instrumentados (precisam de emulador/dispositivo conectado)
./gradlew :presentation:connectedDebugAndroidTest
```

> `NetworkImpl` recebe a URL base via um `String` qualificado com `@Named("networkBaseUrl")` (provido em `NetworkModule` a partir de `BuildConfig.NETWORK_BASE_URL`) em vez de ler o `BuildConfig` diretamente — isso é o que permite `NetworkImplTest` instanciar a classe apontando para um `MockWebServer` local.

## Formatação e lint (Spotless + ktlint)

O estilo do código Kotlin é verificado/formatado pelo [Spotless](https://github.com/diffplug/spotless) usando [ktlint](https://ktlint.github.io/) como motor de regras.

Diferente dos demais convention plugins (que cada módulo aplica no próprio `build.gradle.kts` via `alias(libs.plugins.b256.*)`), o `SpotlessConventionPlugin` **não tem id próprio** nem precisa ser declarado em nenhum módulo: o `RootPlugin` o aplica diretamente, por classe, dentro do mesmo `target.subprojects { ... }` que já registra `graphDump`/`graphUpdate` — ou seja, `:app`, `:data`, `:domain` e `:presentation` ganham as tasks de lint automaticamente, sem precisar de um módulo dedicado nem de tocar no `build.gradle.kts` de cada um.

- **Onde ficam as regras** — no [`.editorconfig`](.editorconfig) da raiz, documentado linha a linha: quais regras padrão do ktlint estão desabilitadas (e o que cada uma faria), a permissão de vírgula final, e a isenção de `@Composable`/`@Test` da checagem de nome em camelCase. O step `ktlint(...)` do Spotless lê esse arquivo automaticamente — a configuração do plugin em si (`SpotlessConventionPlugin.kt`) não repete nenhuma regra de estilo.
- **Escopo** — cobre `src/**/*.kt` (main, test e androidTest) e `*.kts` de cada um dos 4 módulos. **Não cobre** o `build.gradle.kts`/`settings.gradle.kts` da raiz nem o código-fonte do próprio `build-logic/convention` — isso está fora do laço `subprojects { }` que aplica o plugin.

```bash
# Verificar um módulo (falha se houver violação; usado em CI)
./gradlew :data:spotlessCheck

# Verificar todos os módulos
./gradlew spotlessCheck

# Corrigir automaticamente o que for corrigível (formatação); violações que exigem
# intervenção manual (ex.: import com wildcard, nome de arquivo != nome da classe) continuam
# falhando e precisam ser resolvidas à mão
./gradlew spotlessApply
```

## Grafos de dependência de módulos

O `RootPlugin` (`build-logic/convention/src/main/kotlin/RootPlugin.kt`), aplicado na raiz via `alias(libs.plugins.b256.root)`, registra em cada módulo com `build.gradle.kts` duas tasks do Gradle:

- **`graphDump`** — gera o grafo de dependências do módulo em Mermaid, em `<módulo>/build/mermaid/graph.txt` (e a legenda em `legend.txt`), sem alterar nada versionado.
- **`graphUpdate`** — executa `graphDump` e injeta o resultado no `README.md` do próprio módulo, dentro do bloco `<!--region graph--> ... <!--endregion-->` (cria o arquivo com esse template se ele ainda não existir).

### Atualizar o grafo de um módulo específico

```bash
./gradlew :app:graphUpdate
```

(troque `:app` por `:presentation`, `:domain` ou `:data` conforme necessário)

### Atualizar o grafo de todos os módulos de uma vez

```bash
./gradlew graphUpdate
```

> As tasks usam cache do Gradle: se as dependências entre módulos não mudaram desde a última execução, elas aparecem como `UP-TO-DATE` e o `README.md` não é reescrito. Para forçar a regeneração mesmo sem mudanças, use `./gradlew graphUpdate --rerun`.

### Customização

O comportamento pode ser ajustado via propriedades do Gradle (`-P` ou `gradle.properties`):

- `graph.ignoredProjects` — lista de paths de projeto (separados por vírgula) a ignorar no grafo.
- `graph.supportedConfigurations` — quais configurações de dependência considerar (padrão: `api,implementation,baselineProfile,testedApks`).

```bash
./gradlew :app:graphUpdate -Pgraph.ignoredProjects=:core:testing
```

Veja o grafo e a legenda completos de cada módulo em [`app/README.md`](app/README.md), [`presentation/README.md`](presentation/README.md), [`domain/README.md`](domain/README.md) e [`data/README.md`](data/README.md).

## Licença

Distribuído sob a licença MIT — veja [`LICENSE`](LICENSE) para o texto completo.

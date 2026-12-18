# ArabicFix 1.4.0 — Folia 26.1.2 / JDK 21 build

ArabicFix now owns the complete chat path for this server build:

- Arabic shaping for Bedrock/Floodgate recipients.
- Java recipients keep the original readable message.
- LuckPerms chat prefixes remain optional.
- Global mute, local UUID mutes, anti-repeat, delay, and anti-link.
- Configurable automatic replies in `auto-replies.yml`.
- Configurable bad-language moderation in `moderation.yml`.
- Automatic bad-language mute is immediate in memory and persisted to SQLite on a dedicated database thread.

## Requirements

- Folia 26.1.2
- JDK 21 للبناء
- خادم Folia 26.1.2 يعمل بإصدار Java المطلوب منه
- Floodgate is optional but recommended for `BEDROCK_ONLY` mode.
- LuckPerms is optional.

## Build

```bash
mvn clean package
```

Output:

```text
target/ArabicFix-1.4.0-folia-26.1.2-jdk21.jar
```

## Reload

```text
/arabicfix reload
```

This reloads:

- `config.yml`
- `auto-replies.yml`
- `moderation.yml`

## Default auto replies

The bundled `auto-replies.yml` contains 29 editable rules, including:

- `🙂` by itself → `🙂`
- Standalone mentions of `زياد` and `قصي`
- Retirement, leaving, dead-server, and nobody-online jokes
- Discord, admin, report, `/ok`, `/ah`, `/shop`, and `/rtp` help
- Money, rank, OP, lag, lost items, theft, crates, restart, and other chat phrases
- Multiple random responses for retirement, dead-server, and money requests

`config-version: 2` automatically merges missing bundled rules into an older file while preserving existing values. All replies remain editable and can be disabled independently.

## ملاحظة بناء JDK 21

تم ربط المشروع أثناء البناء مع `folia-api 1.21.11-R0.1-SNAPSHOT` لأن هذه الواجهة قابلة للترجمة على JDK 21، بينما يبقى ملف الإضافة متوافقًا مع واجهات Folia المستخدمة على خادم 26.1.2. راجع `JDK21_BUILD_NOTES_AR.md`.

## Multi-dialect moderation 1.3.0

`moderation.yml` now contains 15 ordered groups with 403 editable phrases and 82 randomized public responses. The dialect packs include:

- Algerian Arabic and Algerian Arabizi
- Moroccan Arabic and Moroccan Arabizi
- Tunisian Arabic and Tunisian Arabizi
- Egyptian, Levantine, Gulf, Iraqi, and Sudanese Arabic
- General Arabic and Arabizi fallbacks
- French and English

Each group has a `priority`. Specific dialect groups run before general fallbacks, even when an older config file is upgraded and the new sections are appended later. The default action remains blocking the message and applying a 5-minute mute.

Detection still supports repeated letters, separated letters, Arabic tatweel/diacritics, Latin leetspeak, and common homoglyphs. `config-version: 3` merges all missing dialect groups into an existing moderation file while preserving custom values.

## Chat Actions (1.4.0)

The `chat-actions.yml` file can turn exact chat messages into player commands or private/public replies. Commands run as the player on the Folia entity scheduler, so normal command permissions remain enforced. Default shortcuts include `اوكي` → `/ok`, `شوب` → `/shop`, `مزاد` → `/ah`, `rtp`, crates, stats, and AFK. See `CHAT_ACTIONS_AR.md`.

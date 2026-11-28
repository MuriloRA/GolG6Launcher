# Gol G6 Launcher — MVP 0.1

Projeto inicial em Kotlin + Jetpack Compose, para central Android em paisagem (1024x600).

## Incluído
- Interface escura com detalhes azuis, relógio e cartões de velocidade, RPM, temperatura e tensão.
- Activity registrada como launcher comum e candidata a tela HOME.
- Conexão experimental com ELM327 Bluetooth clássico (SPP), desde que já esteja pareado no Android.
- Inicialização AT e leitura básica de 010C (RPM), 010D (velocidade), 0105 (temperatura do líquido) e ATRV (tensão informada pelo adaptador).

## Ainda é protótipo
- A área do carro é provisória; precisamos de uma foto do seu Gol para personalizar.
- O código inicial suporta Bluetooth clássico SPP. ELM327 BLE exige outra implementação.
- O parser e os tempos de leitura precisam ser testados no adaptador/ECU reais.
- Ainda faltam seleção de dispositivo, reconexão robusta, tratamento completo de erros, integração com controles de mídia, navegação, configurações e serviço em primeiro plano.
- ATRV é a tensão reportada pelo adaptador, não um instrumento de diagnóstico calibrado.
- Não use as leituras como instrumento de segurança ou diagnóstico.

## Abrir no Android Studio
1. Instale o Android Studio e abra esta pasta.
2. Aguarde a sincronização do Gradle.
3. Gere o APK em Build > Build Bundle(s) / APK(s) > Build APK(s).
4. Instale na central e pareie o ELM327 nas configurações Bluetooth antes de conectar.

## Compatibilidade
- minSdk 26, targetSdk 35, compileSdk 35.
- Android 12+ solicita BLUETOOTH_CONNECT para consultar dispositivos pareados.
- A central pode ter restrições próprias para escolher um app como launcher padrão.

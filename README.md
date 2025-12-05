# MINI_CHATGPT-BOT
A SIMPLE VERSION OF CHATGPT CALLED MINI CHATGPT

# Mini QA Chatbot (Java) — Persistent + GUI

A lightweight rule-based Q&A chatbot in Java with:
- Swing GUI (chat window, input, teach flow)
- File-based persistence (learned Q&A saved to `data/knowledge.txt`)
- Simple NLP matching: contains + Levenshtein best-match
- Optional TTS (FreeTTS) support and voice-input hook

## How it works
- Ask any question in the input box.
- If the bot knows an answer it replies. Otherwise it asks you to teach it.
- Learned Q&A pairs are saved permanently to `data/knowledge.txt`.

## Run
Compile and run:

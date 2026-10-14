-- V5 — feedback dos usuários (tarefa 29): o diálogo "Dar feedback" do mockup.
-- É o primeiro dado gerado por usuário e, como o price_history, não se reconstrói pelo sync.
-- Sem conta e sem login: nada de IP, user-agent ou e-mail, só o que a pessoa escreveu (LGPD: o mínimo).
CREATE TABLE feedback (
    id BIGSERIAL PRIMARY KEY,
    usage TEXT,                                    -- "Para que você usaria o Mana Bem?"
    message TEXT,                                  -- "Diga o que quiser"
    name VARCHAR(60),                              -- opcional, para os agradecimentos da página Sobre
    thanks_approved BOOLEAN NOT NULL DEFAULT false, -- o nome só aparece depois de aprovado à mão (tarefa 32)
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT feedback_has_text CHECK (usage IS NOT NULL OR message IS NOT NULL),
    CONSTRAINT feedback_usage_length CHECK (char_length(usage) <= 2000),
    CONSTRAINT feedback_message_length CHECK (char_length(message) <= 2000)
);

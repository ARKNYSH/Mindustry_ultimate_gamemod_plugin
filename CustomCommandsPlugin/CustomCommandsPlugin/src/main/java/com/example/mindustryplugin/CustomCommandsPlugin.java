package com.example.mindustryplugin;

import arc.*;
import arc.struct.*;
import arc.util.*;
import mindustry.*;
import mindustry.content.*;
import mindustry.game.*;
import mindustry.gen.*;
import mindustry.io.*;
import mindustry.maps.*;
import mindustry.mod.*;
import mindustry.net.Administration.*;
import mindustry.net.*;
import mindustry.plugin.*;
import mindustry.world.*;
import java.util.*;
import java.io.*;

public class CustomCommandsPlugin extends Plugin {
    private boolean paused = false;
    private Map<String, String> playerTeams = new HashMap<>();
    private Map<String, Boolean> voteSkipVotes = new HashMap<>();
    private boolean voteSkipActive = false;
    private Timer.Task voteSkipTask;
    private String lastSaveFile = null;

    private final String[] survivalMaps = {"groundZero", "nuclear", "frozen", "desert", "craters"};
    private final String[] attackMaps = {"assault", "onslaught", "siege", "raid", "offensive"};
    private final String[] pvpMaps = {"duel", "arena", "battle", "conflict", "warzone"};

    @Override
    public void init() {
        addCommands();
    }

    private void addCommands() {
        Commands.add("p", "[pause/resume]", "Поставить сервер на паузу или снять с паузы", args -> {
            paused = !paused;
            Vars.state.serverPaused = paused;
            
            if (paused) {
                Call.sendMessage("[accent]Сервер поставлен на паузу.");
            } else {
                Call.sendMessage("[accent]Сервер снят с паузы.");
            }
        });

        Commands.add("coicemap", "[menu]", "Меню выбора следующей карты", args -> {
            showMapMenu(args.player);
        });

        Commands.add("team", "<1|2>", "Выбор команды для PvP", args -> {
            if (args.length < 1) {
                args.player.sendMessage("[scarlet]Использование: /team <1|2>");
                return;
            }
            
            String team = args[0];
            if (!team.equals("1") && !team.equals("2")) {
                args.player.sendMessage("[scarlet]Допустимые значения: 1 или 2");
                return;
            }
            
            playerTeams.put(args.player.uuid(), team);
            args.player.sendMessage("[accent]Вы выбрали команду " + team);
        });

        Commands.add("voteskip", "[y|n]", "Голосование за пропуск карты", args -> {
            if (args.length == 0) {
                startVoteSkip(args.player);
            } else {
                voteForSkip(args.player, args[0]);
            }
        });

        Commands.add("save", "[save]", "Сохранить текущую игру", args -> {
            saveGame(args.player);
        });

        Commands.add("lastsave", "[load]", "Загрузить последнее сохранение", args -> {
            loadLastSave(args.player);
        });
    }

    private void showMapMenu(Player player) {
        StringBuilder menu = new StringBuilder();
        menu.append("[accent]=== Меню выбора карты ===\n\n");
        
        menu.append("[yellow]Выживание:\n");
        for (String map : survivalMaps) {
            menu.append("[white]" + map + "\n");
        }
        
        menu.append("\n[yellow]Атака:\n");
        for (String map : attackMaps) {
            menu.append("[white]" + map + "\n");
        }
        
        menu.append("\n[yellow]PvP:\n");
        for (String map : pvpMaps) {
            menu.append("[white]" + map + "\n");
        }
        
        player.sendMessage(menu.toString());
    }

    private void startVoteSkip(Player player) {
        if (voteSkipActive) {
            player.sendMessage("[scarlet]Голосование уже активно!");
            return;
        }
        
        voteSkipActive = true;
        voteSkipVotes.clear();
        
        Call.sendMessage("[accent]Игрок " + player.name + " начал голосование за пропуск карты!");
        Call.sendMessage("[accent]Используйте /voteskip y для голоса ЗА или /voteskip n для голоса ПРОТИВ");
        
        voteSkipTask = Timer.schedule(() -> {
            checkVoteSkipResults();
        }, 60);
    }

    private void voteForSkip(Player player, String vote) {
        if (!voteSkipActive) {
            player.sendMessage("[scarlet]Сейчас нет активного голосования!");
            return;
        }
        
        if (voteSkipVotes.containsKey(player.uuid())) {
            player.sendMessage("[scarlet]Вы уже проголосовали!");
            return;
        }
        
        boolean voteYes = vote.equalsIgnoreCase("y");
        voteSkipVotes.put(player.uuid(), voteYes);
        
        player.sendMessage("[accent]Ваш голос " + (voteYes ? "[green]ЗА" : "[red]ПРОТИВ") + "[accent] учтён!");
        
        if (voteSkipVotes.size() >= Groups.player.size()) {
            checkVoteSkipResults();
        }
    }

    private void checkVoteSkipResults() {
        if (voteSkipTask != null) {
            voteSkipTask.cancel();
        }
        
        voteSkipActive = false;
        
        int yesVotes = 0;
        int noVotes = 0;
        
        for (Boolean vote : voteSkipVotes.values()) {
            if (vote) yesVotes++;
            else noVotes++;
        }
        
        if (yesVotes > noVotes && yesVotes >= Groups.player.size() / 2) {
            Call.sendMessage("[green]Голосование прошло! Пропускаем карту...");
        } else {
            Call.sendMessage("[scarlet]Голосование не прошло. Карта остаётся.");
        }
    }

    private void saveGame(Player player) {
        try {
            String fileName = "save_" + System.currentTimeMillis() + ".msav";
            File file = new File(Vars.dataDirectory + "/saves/" + fileName);
            
            SaveIO.save(file);
            lastSaveFile = file.getAbsolutePath();
            
            player.sendMessage("[green]Игра сохранена: " + fileName);
            Call.sendMessage("[accent]Игрок " + player.name + " сохранил игру.");
        } catch (Exception e) {
            player.sendMessage("[scarlet]Ошибка при сохранении игры!");
        }
    }

    private void loadLastSave(Player player) {
        if (lastSaveFile == null) {
            player.sendMessage("[scarlet]Нет сохранённых игр!");
            return;
        }
        
        try {
            File file = new File(lastSaveFile);
            if (!file.exists()) {
                player.sendMessage("[scarlet]Файл сохранения не найден!");
                return;
            }
            
            SaveIO.load(file);
            player.sendMessage("[green]Последнее сохранение загружено!");
            Call.sendMessage("[accent]Игрок " + player.name + " загрузил сохранение.");
        } catch (Exception e) {
            player.sendMessage("[scarlet]Ошибка при загрузке сохранения!");
        }
    }

    @Override
    public void registerServerCommands(CommandHandler handler) {
    }

    @Override
    public void registerClientCommands(CommandHandler handler) {
    }

    @Override
    public void onWorldLoad() {
        playerTeams.clear();
        voteSkipActive = false;
        voteSkipVotes.clear();
        
        if (voteSkipTask != null) {
            voteSkipTask.cancel();
        }
    }
}
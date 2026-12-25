package com.hbm.ntm.api.redstoneoverradio;

import java.util.Locale;
import java.util.regex.Pattern;
import com.hbm.ntm.util.HbmCalculator;

/** MS-ES1 with the source-backed First Extended Instruction Set (v1.1). */
public class RTTYMses1Parser implements RTTYScriptParser {
    @Override
    public StatementReturn eval(ParseContext ctx, String line) {
        line = RORChinese.instruction(line);
        String lower = line.toLowerCase(Locale.US);

        // sets the splitter char
        if(lower.startsWith("splitter ")) {
            if(line.length() <= 9) return StatementReturn.PARAMETER_MISSING;
            String splitter = substitute(ctx, line.substring(9), false);
            ctx.setSplitString(splitter);
            return StatementReturn.OK;
        }

        // grabs a fragment based on index
        if(lower.startsWith("split ")) {
            if(line.length() <= 6) return StatementReturn.PARAMETER_MISSING;
            try {
                String statement = substitute(ctx, line.substring(6), true);
                int index = Integer.parseInt(statement);
                if(index < 1) return StatementReturn.PARAMETER_OOB;
                String[] frags = ctx.buffer().split(Pattern.quote(ctx.splitString()));
                if(index > frags.length) return StatementReturn.PARAMETER_OOB;
                ctx.setBuffer(frags[index - 1]);
                return StatementReturn.OK;
            } catch(Throwable ex) { return StatementReturn.PARAMETER_PARSE_ERROR; }
        }

        // counts the amount of fragments in this string
        if(lower.equals("splitcount")) {
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            String[] frags = ctx.buffer().split(Pattern.quote(ctx.splitString()));
            ctx.setBuffer(frags.length + "");
            return StatementReturn.OK;
        }

        // pushes the buffer to stack
        if(lower.equals("push")) {
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            boolean succ = ctx.push(ctx.buffer());
            return succ ? StatementReturn.OK : StatementReturn.STACK_EXCEEDED;
        }

        // pushes the supplied value (or variable) to stack
        if(lower.startsWith("push ")) {
            if(line.length() <= 5) return StatementReturn.PARAMETER_MISSING;
            boolean succ = ctx.push(substitute(ctx, line.substring(5), false));
            return succ ? StatementReturn.OK : StatementReturn.STACK_EXCEEDED;
        }

        // removes the most recent element from stack and writes it to the buffer
        if(lower.equals("pop")) {
            String val = ctx.pop();
            if(val == null) return StatementReturn.UNDEFINED;
            ctx.setBuffer(val);
            return StatementReturn.OK;
        }

        // writes the most recent element to the buffer
        if(lower.equals("peek")) {
            String val = ctx.peek();
            if(val == null) return StatementReturn.UNDEFINED;
            ctx.setBuffer(val);
            return StatementReturn.OK;
        }

        // figures out buffer string's length
        if(lower.equals("length")) {
            ctx.setBuffer("" + ctx.buffer().length());
            return StatementReturn.OK;
        }

        // grabs the first x characters from the buffer and writes them back to the buffer
        if(lower.startsWith("first ")) {
            if(line.length() <= 6) return StatementReturn.PARAMETER_MISSING;
            try {
                int length = Integer.parseInt(substitute(ctx, line.substring(6), true));
                int max = ctx.buffer().length();
                if(length > max) length = max;
                ctx.setBuffer(ctx.buffer().substring(0, length));
                return StatementReturn.OK;
            } catch(Exception x) { return StatementReturn.PARAMETER_PARSE_ERROR; }
        }

        // grabs the last x characters from the buffer and writes them back to the buffer
        if(lower.startsWith("last ")) {
            if(line.length() <= 5) return StatementReturn.PARAMETER_MISSING;
            try {
                int length = Integer.parseInt(substitute(ctx, line.substring(5), true));
                int max = ctx.buffer().length();
                if(length > max) length = max;
                ctx.setBuffer(ctx.buffer().substring(max - length, max));
                return StatementReturn.OK;
            } catch(Exception x) { return StatementReturn.PARAMETER_PARSE_ERROR; }
        }

        // listens to an RoR signal using the supplied channel name and saves it to the buffer
        if(lower.startsWith("poll ")) {
            if(line.length() <= 5) return StatementReturn.PARAMETER_MISSING;
            RTTYSystem.RTTYChannel chan = RTTYSystem.listen(ctx.level(), substitute(ctx, line.substring(5), false));
            if(chan != null && chan.timeStamp() >= ctx.level().getGameTime() - 1) ctx.setBuffer(chan.signalString());
            return StatementReturn.OK;
        }

        // writes the total world time to the buffer
        if(lower.equals("worldtime")) {
            ctx.setBuffer("" + ctx.level().getGameTime());
            return StatementReturn.OK;
        }

        // jump point destination or comment, skip
        if(line.isEmpty() || lower.startsWith("dest ") || lower.startsWith("# ")) {
            return StatementReturn.SKIP;
        }

        // no operation, still eats up a clock cycle
        if(lower.equals("nop")) {
            return StatementReturn.OK;
        }

        // sets the desired clock speed, then skips the operation
        if(lower.startsWith("clockspeed ")) {
            if(line.length() <= 11) return StatementReturn.PARAMETER_MISSING;
            try {
                int speed = Integer.parseInt(line.substring(11));
                if(speed < 1 || speed > ctx.maxClockSpeed()) return StatementReturn.PARAMETER_OOB;
                ctx.setClockSpeed(speed);
            } catch(Throwable ex) { return StatementReturn.PARAMETER_PARSE_ERROR; }
            return StatementReturn.SKIP;
        }

        // sets the script index to the jump point
        if(lower.startsWith("jmp ")) {
            if(line.length() <= 4) return StatementReturn.PARAMETER_MISSING;
            String jmpKey = substitute(ctx, line.substring(4), false);
            if(ctx.jumps().containsKey(jmpKey)) {
                ctx.setCurrent(ctx.jumps().get(jmpKey));
                return StatementReturn.OK;
            }
            return StatementReturn.NO_DESTINATION;
        }

        // sets the script index to the jump point, if the buffer is the string 'true'
        if(lower.startsWith("jmpif ")) {
            if(line.length() <= 6) return StatementReturn.PARAMETER_MISSING;
            if(!ctx.buffer().equals("true")) return StatementReturn.OK;
            String jmpKey = substitute(ctx, line.substring(6), false);
            if(ctx.jumps().containsKey(jmpKey)) {
                ctx.setCurrent(ctx.jumps().get(jmpKey));
                return StatementReturn.OK;
            }
            return StatementReturn.NO_DESTINATION;
        }

        // sets the script index to the jump point, if the buffer is the NOT 'true'
        if(lower.startsWith("jmpnot ")) {
            if(line.length() <= 7) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().equals("true")) return StatementReturn.OK;
            String jmpKey = substitute(ctx, line.substring(7), false);
            if(ctx.jumps().containsKey(jmpKey)) {
                ctx.setCurrent(ctx.jumps().get(jmpKey));
                return StatementReturn.OK;
            }
            return StatementReturn.NO_DESTINATION;
        }

        // ends the tick regardless of remaining clock cycles
        if(lower.equals("endtick")) {
            return StatementReturn.END_TICK;
        }

        // requests unit to shut down
        if(lower.equals("shutdown")) {
            return StatementReturn.SHUTDOWN;
        }

        // loads the requested variable into the buffer
        if(lower.startsWith("load ")) {
            if(line.length() <= 5) return StatementReturn.PARAMETER_MISSING;
            ctx.setBuffer(ctx.variables().getString(line.substring(5)));
            return StatementReturn.OK;
        }

        // saves the buffer with the specified name
        if(lower.startsWith("save ")) {
            if(line.length() <= 5) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            ctx.variables().putString(line.substring(5), ctx.buffer());
            return StatementReturn.OK;
        }

        // stores the specified value in the buffer
        if(lower.startsWith("buffer ")) {
            if(line.length() <= 7) return StatementReturn.PARAMETER_MISSING;
            ctx.setBuffer(line.substring(7));
            return StatementReturn.OK;
        }

        // runs the calculation, allows string substitution, saves result to buffer
        if(lower.startsWith("eval ")) {
            if(line.length() <= 5) return StatementReturn.PARAMETER_MISSING;
            String statement = substitute(ctx, line.substring(5), true);
            try {
                double result = HbmCalculator.evaluateExpression(statement);
                ctx.setBuffer("" + result);
            } catch(Throwable ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // runs the calculation from the buffer, allows string substitution, saves result to buffer
        if(lower.equals("eval")) {
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            String statement = substitute(ctx, ctx.buffer(), true);
            try {
                double result = HbmCalculator.evaluateExpression(statement);
                ctx.setBuffer("" + result);
            } catch(Throwable ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // runs the calculation, allows string substitution, rounds, saves result to buffer,
        if(lower.startsWith("evalr ")) {
            if(line.length() <= 6) return StatementReturn.PARAMETER_MISSING;
            String statement = substitute(ctx, line.substring(6), true);
            try {
                double result = HbmCalculator.evaluateExpression(statement);
                ctx.setBuffer("" + (int) Math.round(result));
            } catch(Throwable ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // runs the calculation from the buffer, allows string substitution, saves rounded result to buffer
        if(lower.equals("evalr")) {
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            String statement = substitute(ctx, ctx.buffer(), true);
            try {
                double result = HbmCalculator.evaluateExpression(statement);
                ctx.setBuffer("" + (int) Math.round(result));
            } catch(Throwable ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // rounds the buffer down to the nearest integer
        if(lower.equals("rounddown") || lower.equals("floor")) {
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            try {
                double d = Double.parseDouble(ctx.buffer());
                ctx.setBuffer("" + (int) Math.floor(d));
            } catch(Exception ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // rounds the buffer up to the nearest integer
        if(lower.equals("roundup") || lower.equals("ceil")) {
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            try {
                double d = Double.parseDouble(ctx.buffer());
                ctx.setBuffer("" + (int) Math.ceil(d));
            } catch(Exception ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // rounds the buffer to the nearest integer (.5 cutoff rule)
        if(lower.equals("round") || lower.equals("nearest")) {
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            try {
                double d = Double.parseDouble(ctx.buffer());
                ctx.setBuffer("" + (int) Math.round(d));
            } catch(Exception ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // concatenate, same as buffer but evaluates $var$ substitutions
        if(lower.startsWith("concat ")) {
            if(line.length() <= 7) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            String concat = substitute(ctx, line.substring(7), false);
            ctx.setBuffer(concat);
            return StatementReturn.OK;
        }

        // compares the buffer with a value, allows substitutions
        if(lower.startsWith("eq ")) {
            if(line.length() <= 3) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            ctx.setBuffer(ctx.buffer().equals(substitute(ctx, line.substring(3), false)) ? "true" : "false");
            return StatementReturn.OK;
        }

        // greater than buffer
        if(lower.startsWith("gtb ")) {
            if(line.length() <= 4) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            try {
                double buffer = Double.parseDouble(ctx.buffer());
                double val =  Double.parseDouble(substitute(ctx, line.substring(4), false));
                ctx.setBuffer(val > buffer ? "true" : "false");
            } catch(Exception ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // lower than buffer
        if(lower.startsWith("ltb ")) {
            if(line.length() <= 4) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            try {
                double buffer = Double.parseDouble(ctx.buffer());
                double val =  Double.parseDouble(substitute(ctx, line.substring(4), false));
                ctx.setBuffer(val < buffer ? "true" : "false");
            } catch(Exception ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // greater than or equal buffer
        if(lower.startsWith("geb ")) {
            if(line.length() <= 4) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            try {
                double buffer = Double.parseDouble(ctx.buffer());
                double val =  Double.parseDouble(substitute(ctx, line.substring(4), false));
                ctx.setBuffer(val >= buffer ? "true" : "false");
            } catch(Exception ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // lower than or equal buffer
        if(lower.startsWith("leb ")) {
            if(line.length() <= 4) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            try {
                double buffer = Double.parseDouble(ctx.buffer());
                double val =  Double.parseDouble(substitute(ctx, line.substring(4), false));
                ctx.setBuffer(val <= buffer ? "true" : "false");
            } catch(Exception ex) { return StatementReturn.ARITHMETIC_EXCEPTION; }
            return StatementReturn.OK;
        }

        // sends an RoR signal using the buffer's contents as the message over the supplied channel
        if(lower.startsWith("send ")) {
            if(line.length() <= 5) return StatementReturn.PARAMETER_MISSING;
            if(ctx.buffer().isEmpty()) return StatementReturn.BUFFER_EMPTY;
            RTTYSystem.broadcast(ctx.level(), substitute(ctx, line.substring(5), false), ctx.buffer());
            return StatementReturn.OK;
        }

        // listens to an RoR signal using the supplied channel name and saves it to the buffer
        if(lower.startsWith("listen ")) {
            if(line.length() <= 7) return StatementReturn.PARAMETER_MISSING;
            RTTYSystem.RTTYChannel chan = RTTYSystem.listen(ctx.level(), substitute(ctx, line.substring(7), false));
            if(chan != null) ctx.setBuffer(chan.signalString());
            return StatementReturn.OK;
        }

        return StatementReturn.UNRECOGNIZED_COMMAND;
    }

    public String substitute(ParseContext ctx, String statement, boolean forceNumber) {
        if(!statement.contains("$")) return statement;

        StringBuilder joined = new StringBuilder("");
        StringBuilder var = new StringBuilder("");
        boolean readingVar = false;

        for(char c : statement.toCharArray()) {

            if(c == '$') {
                if(!readingVar) {
                    readingVar = true;
                } else {
                    String varName = var.toString();
                    if("buffer".equals(varName)) {
                        String variable = ctx.buffer();
                        if(forceNumber && variable.isEmpty()) variable = "0";
                        joined.append(variable);
                        var.delete(0, var.length());
                        readingVar = false;
                    } else {
                        String variable = ctx.variables().getString(varName);
                        if(forceNumber && variable.isEmpty()) variable = "0";
                        joined.append(variable);
                        var.delete(0, var.length());
                        readingVar = false;
                    }
                }
            } else {
                if(readingVar) {
                    var.append(c);
                } else {
                    joined.append(c);
                }
            }
        }

        return joined.toString();
    }

    @Override
    public void generateJumpPoints(ParseContext ctx, String line, int index) {
        line = RORChinese.instruction(line);
        if(line.startsWith("dest ") && line.length() > 5) {
            ctx.jumps().put(line.substring(5), index);
        }
    }
}

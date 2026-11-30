package net.crossly.eclipse.ui;

import java.util.List;

import org.eclipse.jface.text.templates.GlobalTemplateVariables;
import org.eclipse.jface.text.templates.TemplateContext;
import org.eclipse.jface.text.templates.TemplateContextType;
import org.eclipse.jface.text.templates.TemplateVariable;
import org.eclipse.jface.text.templates.TemplateVariableResolver;

/**
 * The template context for Crossly JSON templates. Besides ${cursor}, it knows ${x:choice('a','b')}: a
 * linked field whose values are its parameters, so a trigger, condition or action field offers every
 * type of the schema in a pick list (the counterpart of a VS Code snippet choice).
 */
public class CrosslyContextType extends TemplateContextType {

    public CrosslyContextType() {
        super(CrosslyPlugin.TEMPLATE_CONTEXT, "Crossly JSON");
        addResolver(new GlobalTemplateVariables.Cursor());
        addResolver(new GlobalTemplateVariables.Dollar());
        addResolver(new ChoiceResolver());
    }

    /** ${name:choice('first','second')}: the first parameter is the default, all of them are proposals. */
    public static class ChoiceResolver extends TemplateVariableResolver {
        public ChoiceResolver() {
            super("choice", "A linked field with a list of values");
        }

        @Override
        public void resolve(TemplateVariable variable, TemplateContext context) {
            List<String> params = variable.getVariableType().getParams();
            if (params.isEmpty()) {
                super.resolve(variable, context);
                return;
            }
            variable.setValues(params.toArray(new String[0]));
            variable.setUnambiguous(false);
            variable.setResolved(true);
        }
    }
}
